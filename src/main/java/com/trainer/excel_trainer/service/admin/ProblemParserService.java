package com.trainer.excel_trainer.service.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trainer.excel_trainer.dto.ProblemDto;
import com.trainer.excel_trainer.service.PoiFormulaEvaluator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 비정형 텍스트 → ProblemDto 변환 파서.
 *
 * 지원 패턴 (규칙 기반):
 *   가장 높은/큰  → INDEX+MATCH+MAX
 *   가장 낮은/작은 → INDEX+MATCH+MIN
 *   개수/몇 명    → COUNTIF
 *   합계          → SUMIF
 *   평균          → AVERAGEIF
 *   찾아/조회     → INDEX+MATCH (lookup)
 *   등급/이면     → IF 중첩
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProblemParserService {

    private final PoiFormulaEvaluator evaluator;
    private final ObjectMapper objectMapper;

    // ─── 샘플 데이터 풀 ──────────────────────────────────────────────────────
    private static final String[] NAMES  = {"김철수", "이영희", "박민준", "최수진", "정호석", "강지현"};
    private static final String[] DEPTS  = {"영업부", "개발부", "기획부", "인사부", "영업부", "개발부"};
    private static final String[] CODES  = {"A-01", "B-02", "C-03", "D-04", "A-01", "B-02"};
    private static final int[]    SCORES = {85, 72, 93, 68, 88, 76};
    private static final int[]    SALES  = {1200000, 850000, 1450000, 620000, 980000, 1100000};

    private final Random rnd = new Random(42);

    // ─── Public API ──────────────────────────────────────────────────────────

    public ProblemDto parse(String rawText) {
        FuncType funcType = detectFunction(rawText);
        List<String> fields = extractFields(rawText, funcType);
        List<Map<String, Object>> rawData = generateData(fields, funcType);
        String formula = buildFormula(funcType, fields, rawData.size() - 1); // -1 for header row
        String answerValue = computeAnswer(formula, rawData);

        ProblemDto dto = new ProblemDto();
        dto.setTitle(buildTitle(funcType, fields));
        dto.setDescription(buildDescription(rawText, funcType, fields));
        dto.setRawData(rawData);
        dto.setCorrectFormula(formula);
        dto.setAnswerValue(answerValue);
        dto.setDifficulty(funcType.difficulty);
        dto.setCategory(funcType.category);
        return dto;
    }

    // ─── 함수 유형 감지 ───────────────────────────────────────────────────────

    private FuncType detectFunction(String text) {
        if (contains(text, "가장 높", "가장 큰", "최대", "최고"))    return FuncType.INDEX_MATCH_MAX;
        if (contains(text, "가장 낮", "가장 작", "최소", "최저"))    return FuncType.INDEX_MATCH_MIN;
        if (contains(text, "개수", "몇 명", "몇 개", "건수"))        return FuncType.COUNTIF;
        if (contains(text, "합계", "합산", "총합", "총액"))          return FuncType.SUMIF;
        if (contains(text, "평균"))                                  return FuncType.AVERAGEIF;
        if (contains(text, "등급", "이면", "이상이면", "이하이면"))   return FuncType.IF_NESTED;
        if (contains(text, "찾아", "조회", "구해", "검색"))          return FuncType.INDEX_MATCH;
        return FuncType.INDEX_MATCH; // default
    }

    // ─── 필드명 추출 ──────────────────────────────────────────────────────────

    private List<String> extractFields(String text, FuncType funcType) {
        List<String> fields = new ArrayList<>();

        // 따옴표로 감싼 필드명 우선 추출: '이름', "성적" 등
        var quoted = java.util.regex.Pattern.compile("['\"]([가-힣a-zA-Z]+)['\"]")
                .matcher(text);
        while (quoted.find()) fields.add(quoted.group(1));

        // 조사 앞 명사 추출: X가/이/의/을/를/에서 패턴
        if (fields.size() < 2) {
            var particle = java.util.regex.Pattern.compile("([가-힣]{2,6})[이가의을를에서은는]")
                    .matcher(text);
            while (particle.find()) {
                String cand = particle.group(1);
                if (!isStopWord(cand) && !fields.contains(cand)) fields.add(cand);
            }
        }

        // 필드가 부족하면 기능 유형에 맞는 기본 필드 보충
        if (fields.size() < 2) {
            fields.addAll(switch (funcType) {
                case INDEX_MATCH_MAX, INDEX_MATCH_MIN, INDEX_MATCH -> List.of("이름", "점수");
                case COUNTIF, SUMIF, AVERAGEIF                     -> List.of("부서", "점수");
                case IF_NESTED                                     -> List.of("이름", "점수", "등급");
            });
        }
        return fields.stream().distinct().limit(4).toList();
    }

    private boolean isStopWord(String w) {
        return Set.of("표1", "표2", "다음", "아래", "해당", "조건", "결과", "에서", "셀에").contains(w);
    }

    // ─── 샘플 데이터 생성 ─────────────────────────────────────────────────────

    private List<Map<String, Object>> generateData(List<String> fields, FuncType funcType) {
        List<Map<String, Object>> rows = new ArrayList<>();

        // 헤더 행
        Map<String, Object> header = new LinkedHashMap<>();
        for (int c = 0; c < fields.size(); c++) {
            header.put(colRef(c) + "1", fields.get(c));
        }
        rows.add(header);

        // 데이터 6행
        for (int r = 0; r < 6; r++) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int c = 0; c < fields.size(); c++) {
                row.put(colRef(c) + (r + 2), generateValue(fields.get(c), r, funcType));
            }
            rows.add(row);
        }
        return rows;
    }

    private Object generateValue(String field, int rowIdx, FuncType ft) {
        String f = field.toLowerCase();
        if (f.contains("이름") || f.contains("성명") || f.contains("직원"))  return NAMES[rowIdx];
        if (f.contains("부서") || f.contains("팀"))                           return DEPTS[rowIdx];
        if (f.contains("코드") || f.contains("사번"))                         return CODES[rowIdx];
        if (f.contains("점수") || f.contains("성적") || f.contains("score"))  return SCORES[rowIdx];
        if (f.contains("매출") || f.contains("판매") || f.contains("금액"))   return SALES[rowIdx];
        // 알 수 없는 필드: 숫자 or 문자열 추정
        return (ft == FuncType.COUNTIF || ft == FuncType.SUMIF || ft == FuncType.AVERAGEIF)
                ? 50 + rnd.nextInt(50) : "값" + (rowIdx + 1);
    }

    // ─── 수식 빌드 ────────────────────────────────────────────────────────────

    private String buildFormula(FuncType funcType, List<String> fields, int dataRows) {
        // 기준 컬럼: 첫 번째 = lookup/조건, 두 번째 = 값
        String colA = colRef(0), colB = colRef(Math.min(1, fields.size() - 1));
        String rangeA = colA + "2:" + colA + (dataRows + 1);
        String rangeB = colB + "2:" + colB + (dataRows + 1);

        return switch (funcType) {
            case INDEX_MATCH_MAX -> "=INDEX(" + rangeA + ",MATCH(MAX(" + rangeB + ")," + rangeB + ",0))";
            case INDEX_MATCH_MIN -> "=INDEX(" + rangeA + ",MATCH(MIN(" + rangeB + ")," + rangeB + ",0))";
            case INDEX_MATCH     -> "=INDEX(" + rangeB + ",MATCH(\"" + NAMES[0] + "\"," + rangeA + ",0))";
            case COUNTIF         -> "=COUNTIF(" + rangeB + ",\">=" + pickThreshold(funcType) + "\")";
            case SUMIF           -> "=SUMIF(" + rangeA + ",\"" + DEPTS[0] + "\"," + rangeB + ")";
            case AVERAGEIF       -> "=AVERAGEIF(" + rangeA + ",\"" + DEPTS[0] + "\"," + rangeB + ")";
            case IF_NESTED       -> "=IF(" + colB + "2>=90,\"우수\",IF(" + colB + "2>=80,\"보통\",\"미흡\"))";
        };
    }

    private int pickThreshold(FuncType ft) {
        return (ft == FuncType.COUNTIF) ? 80 : 70;
    }

    private String computeAnswer(String formula, List<Map<String, Object>> rawData) {
        try {
            String json = objectMapper.writeValueAsString(rawData);
            return evaluator.evaluate(formula, json);
        } catch (Exception e) {
            log.warn("[Parser] Formula evaluation failed: {}", e.getMessage());
            return "계산필요";
        }
    }

    // ─── 제목 / 설명 생성 ─────────────────────────────────────────────────────

    private String buildTitle(FuncType ft, List<String> fields) {
        String f0 = fields.get(0), f1 = fields.size() > 1 ? fields.get(1) : "값";
        return switch (ft) {
            case INDEX_MATCH_MAX -> "INDEX/MATCH로 " + f1 + "이 가장 높은 " + f0 + " 조회";
            case INDEX_MATCH_MIN -> "INDEX/MATCH로 " + f1 + "이 가장 낮은 " + f0 + " 조회";
            case INDEX_MATCH     -> "INDEX/MATCH를 이용한 " + f0 + " 기준 데이터 조회";
            case COUNTIF         -> "COUNTIF로 " + f1 + " 조건 해당 건수 집계";
            case SUMIF           -> "SUMIF로 " + f0 + " 조건 " + f1 + " 합계";
            case AVERAGEIF       -> "AVERAGEIF로 " + f0 + " 조건 " + f1 + " 평균";
            case IF_NESTED       -> "중첩 IF로 " + f1 + " 기준 " + f0 + " 등급 산출";
        };
    }

    private String buildDescription(String rawText, FuncType ft, List<String> fields) {
        String base = "[표1]에서 ";
        return switch (ft) {
            case INDEX_MATCH_MAX -> base + fields.get(1) + "이 가장 높은 사람의 " + fields.get(0) + "을 구하시오.";
            case INDEX_MATCH_MIN -> base + fields.get(1) + "이 가장 낮은 사람의 " + fields.get(0) + "을 구하시오.";
            case COUNTIF         -> base + fields.get(1) + "이 80 이상인 항목의 개수를 구하시오.";
            case SUMIF           -> base + fields.get(0) + "이 '" + DEPTS[0] + "'인 " + fields.get(1) + "의 합계를 구하시오.";
            case AVERAGEIF       -> base + fields.get(0) + "이 '" + DEPTS[0] + "'인 " + fields.get(1) + "의 평균을 구하시오.";
            case IF_NESTED       -> base + fields.get(1) + "이 90 이상이면 '우수', 80 이상이면 '보통', 그 외는 '미흡'으로 구하시오.";
            default              -> base + rawText;
        };
    }

    // ─── 유틸 ─────────────────────────────────────────────────────────────────

    private String colRef(int index) {
        return String.valueOf((char) ('A' + index));
    }

    private boolean contains(String text, String... keywords) {
        for (String kw : keywords) if (text.contains(kw)) return true;
        return false;
    }

    // ─── 함수 유형 열거 ───────────────────────────────────────────────────────

    private enum FuncType {
        INDEX_MATCH_MAX(5, "찾기/참조"),
        INDEX_MATCH_MIN(5, "찾기/참조"),
        INDEX_MATCH    (4, "찾기/참조"),
        COUNTIF        (3, "수학/통계"),
        SUMIF          (3, "수학/통계"),
        AVERAGEIF      (3, "수학/통계"),
        IF_NESTED      (4, "논리/통계");

        final int difficulty;
        final String category;
        FuncType(int d, String c) { difficulty = d; category = c; }
    }
}
