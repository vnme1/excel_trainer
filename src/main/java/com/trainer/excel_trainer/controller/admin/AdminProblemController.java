package com.trainer.excel_trainer.controller.admin;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trainer.excel_trainer.dto.ProblemDto;
import com.trainer.excel_trainer.dto.admin.AdminProblemDto;
import com.trainer.excel_trainer.dto.admin.BatchProblemRequest;
import com.trainer.excel_trainer.dto.admin.BatchProblemResponse;
import com.trainer.excel_trainer.dto.admin.GenerateBatchRequest;
import com.trainer.excel_trainer.dto.admin.GenerateBatchResponse;
import com.trainer.excel_trainer.dto.admin.MutateRequest;
import com.trainer.excel_trainer.dto.admin.ParseRequest;
import com.trainer.excel_trainer.entity.Problem;
import com.trainer.excel_trainer.entity.ProblemPattern;
import com.trainer.excel_trainer.repository.ProblemPatternRepository;
import com.trainer.excel_trainer.repository.ProblemRepository;
import com.trainer.excel_trainer.service.admin.ProblemGeneratorService;
import com.trainer.excel_trainer.service.admin.ProblemMutatorService;
import com.trainer.excel_trainer.service.admin.ProblemParserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * 관리자 전용 문제 관리 API.
 * 모든 엔드포인트는 ROLE_ADMIN 권한이 필요하다.
 * SecurityConfig에서 /api/admin/** 경로 전체를 hasRole("ADMIN")으로 보호한다.
 */
@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminProblemController {

    private final ProblemParserService parserService;
    private final ProblemMutatorService mutatorService;
    private final ProblemGeneratorService generatorService;
    private final ProblemRepository problemRepository;
    private final ProblemPatternRepository patternRepository;
    private final ObjectMapper objectMapper;

    // ─── 1. 문제 파서: 비정형 텍스트 → ProblemDto 미리보기 ─────────────────────

    /**
     * POST /api/admin/parse
     *
     * 크롤링된 비정형 텍스트를 분석하여 rawData(JSON)와 correctFormula를 생성한다.
     * DB에는 저장하지 않으므로 검토 후 /batch-problems로 적재할 수 있다.
     *
     * 요청 예시:
     * { "text": "표1에서 성적이 가장 높은 사람의 이름을 구하시오" }
     */
    @PostMapping("/parse")
    public ResponseEntity<ProblemDto> parse(@Valid @RequestBody ParseRequest request) {
        log.info("[Admin] parse request: '{}'", abbreviate(request.getText(), 80));
        ProblemDto dto = parserService.parse(request.getText());
        return ResponseEntity.ok(dto);
    }

    // ─── 2. 문제 변주기: 기존 문제 숫자/조건값 변경 ───────────────────────────

    /**
     * POST /api/admin/problems/{id}/mutate
     *
     * 지정한 문제를 기반으로 숫자 데이터 또는 수식 임계값을 변경하여 새 문제를 생성하고 저장한다.
     * 원본 문제는 그대로 유지되며, 변형된 문제가 별도로 저장된다.
     *
     * 요청 예시:
     * { "strategy": "BOTH" }
     */
    @PostMapping("/problems/{id}/mutate")
    public ResponseEntity<AdminProblemDto> mutate(
            @PathVariable Long id,
            @Valid @RequestBody MutateRequest request) {

        log.info("[Admin] mutate problem id={} strategy={}", id, request.getStrategy());
        Problem variant = mutatorService.mutate(id, request.getStrategy());
        return ResponseEntity.ok(toAdminDto(variant));
    }

    // ─── 3. 크롤링 데이터 Bulk Insert ────────────────────────────────────────

    /**
     * POST /api/admin/batch-problems
     *
     * 여러 문제를 한 번에 DB에 적재한다.
     * 중복 체크:
     *   - title 중복 → DUPLICATE_TITLE 사유로 skip
     *   - description(지문) 중복 → DUPLICATE_DESC 사유로 skip
     *
     * 요청 예시:
     * {
     *   "problems": [
     *     {
     *       "title": "...",
     *       "description": "...",
     *       "rawData": [...],
     *       "correctFormula": "=COUNTIF(...)",
     *       "answerValue": "3",
     *       "difficulty": 3,
     *       "category": "수학/통계"
     *     }
     *   ]
     * }
     */
    @PostMapping("/batch-problems")
    public ResponseEntity<BatchProblemResponse> batchInsert(
            @Valid @RequestBody BatchProblemRequest request) {

        List<Long> savedIds = new ArrayList<>();
        List<String> skippedReasons = new ArrayList<>();

        for (ProblemDto dto : request.getProblems()) {
            // 제목 중복 체크
            if (dto.getTitle() != null && problemRepository.existsByTitle(dto.getTitle())) {
                skippedReasons.add("DUPLICATE_TITLE: " + dto.getTitle());
                log.debug("[Admin] skipped duplicate title: '{}'", dto.getTitle());
                continue;
            }
            // 지문(description) 중복 체크
            if (dto.getDescription() != null
                    && problemRepository.existsByDescription(dto.getDescription())) {
                skippedReasons.add("DUPLICATE_DESC: " + abbreviate(dto.getDescription(), 50));
                log.debug("[Admin] skipped duplicate description for '{}'", dto.getTitle());
                continue;
            }
            // 저장
            try {
                Problem saved = problemRepository.save(toEntity(dto));
                savedIds.add(saved.getId());
                log.debug("[Admin] saved problem id={} title='{}'", saved.getId(), saved.getTitle());
            } catch (Exception e) {
                skippedReasons.add("ERROR: " + dto.getTitle() + " — " + e.getMessage());
                log.warn("[Admin] failed to save '{}': {}", dto.getTitle(), e.getMessage());
            }
        }

        log.info("[Admin] batch-problems complete — saved={} skipped={}",
                savedIds.size(), skippedReasons.size());
        return ResponseEntity.ok(new BatchProblemResponse(
                savedIds.size(), skippedReasons.size(), savedIds, skippedReasons));
    }

    // ─── 4. 패턴 목록 조회 ────────────────────────────────────────────────────

    /**
     * GET /api/admin/patterns
     * 활성화된 기출 패턴 목록 반환.
     */
    @GetMapping("/patterns")
    public ResponseEntity<List<ProblemPattern>> listPatterns() {
        return ResponseEntity.ok(patternRepository.findAllByActiveTrue());
    }

    // ─── 5. LLM 기반 배치 생성 ───────────────────────────────────────────────

    /**
     * POST /api/admin/generate-batch
     *
     * 지정한 패턴으로 Claude API를 호출하여 문제를 count개 생성한 후 DB에 저장한다.
     * 생성 실패(LLM 오류, 검증 실패)나 중복은 건너뛰고 나머지를 저장한다.
     *
     * 요청 예시:
     * { "patternId": 1, "count": 10 }
     */
    @PostMapping("/generate-batch")
    public ResponseEntity<GenerateBatchResponse> generateBatch(
            @Valid @RequestBody GenerateBatchRequest request) {

        ProblemPattern pattern = patternRepository.findById(request.getPatternId())
                .orElseThrow(() -> new NoSuchElementException(
                        "패턴을 찾을 수 없습니다: " + request.getPatternId()));

        log.info("[Admin] generate-batch patternId={} count={}", request.getPatternId(), request.getCount());

        // Phase 1: LLM 생성 (트랜잭션 밖)
        ProblemGeneratorService.BatchResult result =
                generatorService.generateBatch(pattern, request.getCount());

        // Phase 2: 중복 필터 후 DB 일괄 저장 (@Transactional in generatorService)
        List<String> skippedReasons = new ArrayList<>();
        List<Long> savedIds = generatorService.saveBatch(result.generated(), skippedReasons);

        List<String> allIssues = new ArrayList<>(result.failures());
        allIssues.addAll(skippedReasons);

        log.info("[Admin] generate-batch complete — requested={} generated={} saved={} skipped={} failed={}",
                request.getCount(), result.generated().size(), savedIds.size(),
                skippedReasons.size(), result.failures().size());

        return ResponseEntity.ok(new GenerateBatchResponse(
                request.getCount(),
                result.generated().size(),
                savedIds.size(),
                skippedReasons.size(),
                result.failures().size(),
                savedIds,
                allIssues));
    }

    // ─── 예외 핸들러 ─────────────────────────────────────────────────────────

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(NoSuchElementException ex) {
        return ResponseEntity.status(404).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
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

    private AdminProblemDto toAdminDto(Problem p) {
        try {
            List<Map<String, Object>> rawData = objectMapper.readValue(
                    p.getRawData(), new TypeReference<>() {});
            return new AdminProblemDto(
                    p.getId(), p.getTitle(), p.getDescription(),
                    rawData, p.getCorrectFormula(), p.getAnswerValue(),
                    p.getDifficulty(), p.getCategory());
        } catch (Exception e) {
            throw new IllegalStateException("rawData 역직렬화 실패: " + p.getId(), e);
        }
    }

    private String abbreviate(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...";
    }
}
