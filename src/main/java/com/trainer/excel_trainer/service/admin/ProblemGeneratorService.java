package com.trainer.excel_trainer.service.admin;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trainer.excel_trainer.config.AppProperties;
import com.trainer.excel_trainer.dto.ProblemDto;
import com.trainer.excel_trainer.entity.Problem;
import com.trainer.excel_trainer.entity.ProblemPattern;
import com.trainer.excel_trainer.repository.ProblemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Claude API를 호출하여 ProblemPattern 기반의 문제를 자동 생성한다.
 *
 * 흐름:
 *   1. buildPrompt(pattern) → 프롬프트 생성
 *   2. callClaude(prompt)   → Claude API 호출 → JSON 문자열 반환
 *   3. parseDto(json)       → ProblemDto 역직렬화
 *   4. validate(dto)        → 플랫폼 규격 검증
 *   5. saveBatch(dtos)      → DB 적재 (단일 트랜잭션)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProblemGeneratorService {

    private static final String CLAUDE_API_URL = "https://api.anthropic.com/v1/messages";
    private static final String ANTHROPIC_VERSION = "2023-06-01";

    /**
     * Claude에게 전달할 시스템 프롬프트.
     * rawData 구조, 수식 규칙 등을 명시하여 형식 오류를 최소화한다.
     */
    private static final String SYSTEM_PROMPT = """
            당신은 대한민국 컴퓨터활용능력 1급 실기(계산작업) 문제를 생성하는 전문가입니다.
            아래 JSON 형식을 정확히 따라 문제를 1개 생성하세요. JSON 외의 텍스트는 절대 포함하지 마세요.

            [요구 형식]
            {
              "title": "함수명이 포함된 30자 이내의 문제 제목",
              "description": "[표1]에서 시작하는 구체적인 지시문",
              "rawData": [
                {"A1": "컬럼1헤더", "B1": "컬럼2헤더"},
                {"A2": 값, "B2": 값},
                {"A3": 값, "B3": 값},
                {"A4": 값, "B4": 값},
                {"A5": 값, "B5": 값},
                {"A6": 값, "B6": 값},
                {"A7": 값, "B7": 값}
              ],
              "correctFormula": "=실제수식(반드시 = 로 시작)",
              "answerValue": "correctFormula를 rawData에 적용한 실제 결과값",
              "difficulty": 1에서 5 사이의 정수,
              "category": "찾기/참조 또는 수학/통계 또는 논리/통계 중 하나"
            }

            [중요 규칙]
            1. rawData는 반드시 헤더 1행 + 데이터 6행 = 총 7개 Map으로 구성
            2. 셀 참조는 "A1", "B2" 형식만 허용 (공백 없음)
            3. correctFormula의 셀 범위는 rawData에 실제로 존재하는 범위만 사용
            4. answerValue는 correctFormula를 rawData에 직접 계산한 정확한 결과
            5. 숫자는 JSON number 타입, 문자열은 JSON string 타입으로 입력
            6. 한국어 데이터(이름, 부서, 지역, 제품명 등) 사용
            """;

    private final AppProperties appProperties;
    private final ProblemRepository problemRepository;
    private final ObjectMapper objectMapper;

    // RestClient는 필드로 생성 (Spring Boot 3.2+ 기본 제공)
    private final RestClient restClient = RestClient.create();

    // ─── Public API ──────────────────────────────────────────────────────────

    /**
     * 단일 문제 생성 (미리보기용, DB 저장 안 함).
     */
    public ProblemDto generate(ProblemPattern pattern) {
        assertApiConfigured();
        String prompt = buildPrompt(pattern);
        String rawJson = callClaude(prompt);
        ProblemDto dto = parseDto(rawJson);
        validate(dto);
        return dto;
    }

    /**
     * 배치 생성 — LLM을 count번 호출하여 List<ProblemDto> 반환.
     * 개별 실패는 failures 리스트에 기록하고 나머지는 계속 진행.
     */
    public BatchResult generateBatch(ProblemPattern pattern, int count) {
        assertApiConfigured();
        List<ProblemDto> generated = new ArrayList<>();
        List<String> failures     = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            try {
                generated.add(generate(pattern));
                log.debug("[Generator] {}/{} generated for pattern '{}'", i + 1, count, pattern.getPatternKey());
            } catch (Exception e) {
                log.warn("[Generator] Generation {}/{} failed: {}", i + 1, count, e.getMessage());
                failures.add(String.format("[%d/%d] %s", i + 1, count, e.getMessage()));
            }
        }
        return new BatchResult(generated, failures);
    }

    /**
     * 중복 필터링 후 DB 일괄 저장.
     * 단일 트랜잭션 — saveAll로 Hibernate flush 최소화.
     */
    @Transactional
    public List<Long> saveBatch(List<ProblemDto> dtos, List<String> skippedOut) {
        List<Problem> toSave = new ArrayList<>();

        for (ProblemDto dto : dtos) {
            if (problemRepository.existsByTitle(dto.getTitle())) {
                skippedOut.add("DUPLICATE_TITLE: " + dto.getTitle());
                continue;
            }
            if (dto.getDescription() != null
                    && problemRepository.existsByDescription(dto.getDescription())) {
                skippedOut.add("DUPLICATE_DESC: " + abbreviate(dto.getDescription(), 50));
                continue;
            }
            try {
                toSave.add(toEntity(dto));
            } catch (Exception e) {
                skippedOut.add("CONVERT_ERROR: " + dto.getTitle() + " — " + e.getMessage());
            }
        }

        List<Problem> saved = problemRepository.saveAll(toSave);
        log.info("[Generator] saveBatch: {} saved, {} skipped.", saved.size(), skippedOut.size());
        return saved.stream().map(Problem::getId).toList();
    }

    // ─── 프롬프트 빌드 ────────────────────────────────────────────────────────

    private String buildPrompt(ProblemPattern pattern) {
        return String.format("""
                다음 패턴으로 컴활 1급 계산작업 문제를 1개 생성하세요.

                [패턴 정보]
                패턴명: %s
                수식 템플릿: %s
                카테고리: %s
                난이도: %d/5

                [추가 지침]
                %s

                위 규칙을 모두 지켜 JSON만 출력하세요.
                """,
                pattern.getName(),
                pattern.getFormulaTemplate(),
                pattern.getCategory(),
                pattern.getDifficulty(),
                pattern.getPromptHint() != null ? pattern.getPromptHint() : "없음"
        );
    }

    // ─── Claude API 호출 ──────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private String callClaude(String userPrompt) {
        Map<String, Object> body = Map.of(
                "model",      appProperties.getAnthropic().getModel(),
                "max_tokens", 2048,
                "system",     SYSTEM_PROMPT,
                "messages",   List.of(Map.of("role", "user", "content", userPrompt))
        );

        String rawResponse = restClient.post()
                .uri(CLAUDE_API_URL)
                .header("x-api-key",          appProperties.getAnthropic().getApiKey())
                .header("anthropic-version",   ANTHROPIC_VERSION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        try {
            JsonNode root    = objectMapper.readTree(rawResponse);
            JsonNode content = root.path("content");
            if (content.isArray() && content.size() > 0) {
                return content.get(0).path("text").asText();
            }
            throw new IllegalStateException("Claude 응답에 content가 없습니다: " + rawResponse);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Claude 응답 파싱 실패: " + e.getMessage(), e);
        }
    }

    // ─── 응답 파싱 & 검증 ─────────────────────────────────────────────────────

    private ProblemDto parseDto(String text) {
        // Claude가 markdown 코드 블록으로 감쌀 경우 제거
        String json = text.trim();
        if (json.startsWith("```")) {
            json = json.replaceAll("(?s)```json\\s*", "")
                       .replaceAll("(?s)```\\s*", "")
                       .trim();
        }
        try {
            return objectMapper.readValue(json, ProblemDto.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("생성된 JSON 파싱 실패: " + e.getMessage() + "\n원문: " + abbreviate(text, 200), e);
        }
    }

    private void validate(ProblemDto dto) {
        List<String> errors = new ArrayList<>();

        if (isBlank(dto.getTitle()))                                   errors.add("title 없음");
        if (isBlank(dto.getDescription()))                             errors.add("description 없음");
        if (dto.getRawData() == null || dto.getRawData().size() < 2)   errors.add("rawData 부족 (헤더+1행 이상 필요)");
        if (isBlank(dto.getCorrectFormula()))                          errors.add("correctFormula 없음");
        else if (!dto.getCorrectFormula().startsWith("="))             errors.add("correctFormula가 = 로 시작하지 않음");
        if (dto.getAnswerValue() == null)                              errors.add("answerValue 없음");
        if (dto.getDifficulty() == null
                || dto.getDifficulty() < 1 || dto.getDifficulty() > 5) errors.add("difficulty가 1-5 범위 아님");
        if (isBlank(dto.getCategory()))                                errors.add("category 없음");

        if (!errors.isEmpty()) {
            throw new IllegalStateException("생성된 문제가 유효하지 않습니다: " + String.join(", ", errors));
        }
    }

    // ─── 변환 헬퍼 ───────────────────────────────────────────────────────────

    private Problem toEntity(ProblemDto dto) throws Exception {
        Problem p = new Problem();
        p.setTitle(dto.getTitle());
        p.setDescription(dto.getDescription());
        p.setRawData(objectMapper.writeValueAsString(dto.getRawData()));
        p.setCorrectFormula(dto.getCorrectFormula());
        p.setAnswerValue(String.valueOf(dto.getAnswerValue()));
        p.setDifficulty(dto.getDifficulty());
        p.setCategory(dto.getCategory());
        return p;
    }

    private void assertApiConfigured() {
        if (!appProperties.getAnthropic().isConfigured()) {
            throw new IllegalStateException(
                    "ANTHROPIC_API_KEY가 설정되지 않았습니다. .env 파일을 확인하세요.");
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String abbreviate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    // ─── 내부 결과 타입 ───────────────────────────────────────────────────────

    public record BatchResult(List<ProblemDto> generated, List<String> failures) {}
}
