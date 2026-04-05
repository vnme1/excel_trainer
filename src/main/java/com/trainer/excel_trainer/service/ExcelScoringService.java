package com.trainer.excel_trainer.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trainer.excel_trainer.dto.ScoreResponse;
import com.trainer.excel_trainer.dto.SubmitRequest;
import com.trainer.excel_trainer.entity.Problem;
import com.trainer.excel_trainer.entity.UserProblemLog;
import com.trainer.excel_trainer.repository.ProblemRepository;
import com.trainer.excel_trainer.repository.UserProblemLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.FormulaParseException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExcelScoringService {

    private static final int FORMULA_ROW = 99;
    private static final int FORMULA_COL = 26; // AA100

    private static final Set<String> BLOCKED_FUNCTIONS =
            Set.of("HYPERLINK", "WEBSERVICE", "ENCODEURL", "FILTERXML");

    private final ProblemRepository problemRepository;
    private final UserProblemLogRepository logRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public ScoreResponse score(Long problemId, SubmitRequest request) {
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new NoSuchElementException("문제를 찾을 수 없습니다: " + problemId));

        String rawFormula = request.getFormula().trim();

        // 배열 수식: {=수식} 형식 감지 (Ctrl+Shift+Enter)
        boolean isArrayFormula = rawFormula.startsWith("{=") && rawFormula.endsWith("}");
        String formula = isArrayFormula
                ? rawFormula.substring(2, rawFormula.length() - 1)   // {= 와 } 제거
                : (rawFormula.startsWith("=") ? rawFormula.substring(1) : rawFormula);

        guardFormula(formula);

        ScoreResponse response;
        boolean correct = false;
        String computed = null;

        try {
            computed = evaluateWithData(formula, problem.getRawData(), isArrayFormula);
            correct  = normalize(computed).equals(normalize(problem.getAnswerValue()));

            response = correct
                    ? ScoreResponse.builder()
                        .correct(true)
                        .submittedFormula(rawFormula)
                        .resultValue(computed)
                        .message("정답입니다! 잘 하셨습니다.")
                        .build()
                    : ScoreResponse.builder()
                        .correct(false)
                        .submittedFormula(rawFormula)
                        .resultValue(computed)
                        .expectedValue(problem.getAnswerValue())
                        .message("오답입니다. 다시 시도해보세요.")
                        .hint(buildHint(computed, problem.getAnswerValue()))
                        .build();

        } catch (FormulaParseException e) {
            log.debug("Formula parse error problemId={}: {}", problemId, e.getMessage());
            response = errorResponse(rawFormula, translateParseError(e.getMessage()));
        } catch (IllegalArgumentException e) {
            response = errorResponse(rawFormula, e.getMessage());
        } catch (Exception e) {
            log.warn("Scoring error problemId={}", problemId, e);
            response = errorResponse(rawFormula, "수식 계산 중 오류: " + translateRuntimeError(e));
        }

        saveLog(request, problem, rawFormula, correct);
        return response;
    }

    // ─── Log 저장 ─────────────────────────────────────────────────────────────

    private void saveLog(SubmitRequest req, Problem problem, String formula, boolean correct) {
        try {
            int attempt = logRepository.countByUserIdAndProblemId(req.getUserId(), problem.getId()) + 1;

            UserProblemLog log = new UserProblemLog();
            log.setUserId(req.getUserId());
            log.setProblem(problem);
            log.setSubmittedFormula(formula);
            log.setCorrect(correct);
            log.setElapsedMs(req.getElapsedMs());
            log.setAttemptNumber(attempt);

            logRepository.save(log);
        } catch (Exception e) {
            // 로그 저장 실패가 채점 결과에 영향을 주지 않도록 예외 흡수
            log.warn("Failed to save problem log for userId={}", req.getUserId(), e);
        }
    }

    // ─── POI 계산 ─────────────────────────────────────────────────────────────

    private String evaluateWithData(String formula, String rawDataJson, boolean isArrayFormula) throws Exception {
        List<Map<String, Object>> rows = objectMapper.readValue(rawDataJson, new TypeReference<>() {});

        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();

            for (Map<String, Object> rowMap : rows) {
                for (Map.Entry<String, Object> entry : rowMap.entrySet()) {
                    CellReference ref = new CellReference(entry.getKey());
                    Row row = getOrCreateRow(sheet, ref.getRow());
                    Cell cell = row.createCell(ref.getCol());
                    populateCell(cell, entry.getValue());
                }
            }

            Cell formulaCell;
            if (isArrayFormula) {
                // 배열 수식: Sheet.setArrayFormula 사용 (단일 셀 범위)
                CellRangeAddress range = new CellRangeAddress(
                        FORMULA_ROW, FORMULA_ROW, FORMULA_COL, FORMULA_COL);
                sheet.setArrayFormula(formula, range);
                formulaCell = getOrCreateRow(sheet, FORMULA_ROW).getCell(FORMULA_COL);
            } else {
                formulaCell = getOrCreateRow(sheet, FORMULA_ROW).createCell(FORMULA_COL);
                formulaCell.setCellFormula(formula);
            }

            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            return extractResult(evaluator.evaluate(formulaCell));
        }
    }

    private void populateCell(Cell cell, Object value) {
        if (value instanceof Number)  cell.setCellValue(((Number) value).doubleValue());
        else if (value instanceof Boolean) cell.setCellValue((Boolean) value);
        else if (value != null)       cell.setCellValue(value.toString());
    }

    private String extractResult(CellValue cv) {
        return switch (cv.getCellType()) {
            case NUMERIC -> formatNumeric(cv.getNumberValue());
            case STRING  -> cv.getStringValue();
            case BOOLEAN -> cv.getBooleanValue() ? "TRUE" : "FALSE";
            case ERROR   -> translateErrorCode(cv.getErrorValue());
            default      -> "";
        };
    }

    private String normalize(String value) {
        if (value == null) return "";
        String s = value.trim();
        try {
            double d = Double.parseDouble(s);
            return (d == Math.floor(d) && !Double.isInfinite(d))
                    ? String.valueOf((long) d) : String.valueOf(d);
        } catch (NumberFormatException e) {
            return s.toLowerCase();
        }
    }

    private String formatNumeric(double v) {
        return (v == Math.floor(v) && !Double.isInfinite(v))
                ? String.valueOf((long) v) : String.valueOf(v);
    }

    private Row getOrCreateRow(Sheet sheet, int rowNum) {
        Row row = sheet.getRow(rowNum);
        return row != null ? row : sheet.createRow(rowNum);
    }

    // ─── Validation & Error Translation ──────────────────────────────────────

    private void guardFormula(String formula) {
        String upper = formula.toUpperCase();
        for (String blocked : BLOCKED_FUNCTIONS) {
            if (upper.contains(blocked))
                throw new IllegalArgumentException("사용이 금지된 함수입니다: " + blocked);
        }
    }

    private static ScoreResponse errorResponse(String formula, String hint) {
        return ScoreResponse.builder()
                .correct(false).submittedFormula(formula)
                .message("수식에 오류가 있습니다.").hint(hint).build();
    }

    private String translateParseError(String msg) {
        if (msg == null) return "수식 구문 오류입니다.";
        String m = msg.toLowerCase();
        if (m.contains("too few"))      return "인수가 부족합니다. 괄호 안 인수 개수를 확인해주세요.";
        if (m.contains("too many"))     return "인수가 너무 많습니다. 불필요한 쉼표를 제거해주세요.";
        if (m.contains("unrecognized")) return "함수명을 찾을 수 없습니다. 철자를 확인해주세요.";
        if (m.contains("unexpected") || m.contains("mismatched"))
                                        return "괄호가 맞지 않습니다. 여는/닫는 괄호를 확인해주세요.";
        return "수식 구문 오류: " + msg;
    }

    private String translateErrorCode(byte code) {
        return switch (code) {
            case 0  -> "빈 범위 교차 오류 (#NULL!)";
            case 7  -> "0으로 나눌 수 없습니다 (#DIV/0!)";
            case 15 -> "값 형식 오류 — 인수 타입을 확인해주세요 (#VALUE!)";
            case 23 -> "참조 오류 — 셀 범위를 확인해주세요 (#REF!)";
            case 29 -> "함수명 오류 — 이름 철자를 확인해주세요 (#NAME?)";
            case 36 -> "숫자 범위 오류 (#NUM!)";
            case 42 -> "값을 찾을 수 없습니다 — MATCH/VLOOKUP 범위를 확인해주세요 (#N/A)";
            default -> "계산 오류 (코드: " + code + ")";
        };
    }

    private String translateRuntimeError(Exception e) {
        String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
        if (msg.contains("circular")) return "순환 참조가 발생했습니다.";
        if (msg.contains("ref"))      return "참조 오류입니다.";
        return e.getClass().getSimpleName();
    }

    private String buildHint(String computed, String expected) {
        try {
            double c = Double.parseDouble(computed), ex = Double.parseDouble(expected);
            return String.format("계산 결과가 정답보다 %.0f %s.", Math.abs(c - ex), c > ex ? "큽니다" : "작습니다");
        } catch (NumberFormatException e) {
            return "결과값의 형식이나 범위를 다시 확인해보세요.";
        }
    }
}
