package com.trainer.excel_trainer.service;

import lombok.RequiredArgsConstructor;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Apache POI 수식 평가 공용 컴포넌트.
 *
 * FormulaService (데이터 없이 단순 평가)와
 * ExcelScoringService (rawData 주입 후 채점 평가) 모두 이 클래스를 사용한다.
 * HSSFWorkbook 생성·평가·정리 로직이 한 곳에만 존재한다.
 */
@Component
@RequiredArgsConstructor
public class PoiFormulaEvaluator {

    private static final int FORMULA_ROW = 99;
    private static final int FORMULA_COL = 26; // 100행 AA열 — 데이터 영역(A1~Z50) 밖

    private static final Set<String> BLOCKED_FUNCTIONS =
            Set.of("HYPERLINK", "WEBSERVICE", "ENCODEURL", "FILTERXML");

    // ─── Public API ──────────────────────────────────────────────────────────

    /**
     * 셀 데이터 없이 수식만 평가한다 (FormulaController용).
     * 예: =SUM(1,2,3), =IF(10>5,"크다","작다")
     */
    public Result evaluate(String rawFormula) throws Exception {
        return evaluate(rawFormula, List.of(), false);
    }

    /**
     * rawData 셀 데이터를 가상 워크북에 채운 뒤 수식을 평가한다 (채점용).
     *
     * @param rawFormula     사용자가 입력한 수식 (= 접두사 포함 가능, 배열 수식은 {=...})
     * @param rows           문제의 rawData — List<Map<CellRef, value>>
     * @param isArrayFormula 배열 수식 여부 ({= ... } 형식)
     */
    public Result evaluate(String rawFormula, List<Map<String, Object>> rows,
                           boolean isArrayFormula) throws Exception {
        String formula = stripPrefix(rawFormula, isArrayFormula);
        guardFormula(formula);

        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            populateSheet(sheet, rows);

            Cell formulaCell = placeFormula(sheet, formula, isArrayFormula);
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            return toResult(evaluator.evaluate(formulaCell));
        }
    }

    // ─── Sheet population ────────────────────────────────────────────────────

    private void populateSheet(Sheet sheet, List<Map<String, Object>> rows) {
        for (Map<String, Object> rowMap : rows) {
            for (Map.Entry<String, Object> entry : rowMap.entrySet()) {
                CellReference ref = new CellReference(entry.getKey());
                Row row = getOrCreate(sheet, ref.getRow());
                populateCell(row.createCell(ref.getCol()), entry.getValue());
            }
        }
    }

    private Cell placeFormula(Sheet sheet, String formula, boolean isArrayFormula) {
        if (isArrayFormula) {
            CellRangeAddress range = new CellRangeAddress(
                    FORMULA_ROW, FORMULA_ROW, FORMULA_COL, FORMULA_COL);
            sheet.setArrayFormula(formula, range);
            return getOrCreate(sheet, FORMULA_ROW).getCell(FORMULA_COL);
        }
        Cell cell = getOrCreate(sheet, FORMULA_ROW).createCell(FORMULA_COL);
        cell.setCellFormula(formula);
        return cell;
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private Row getOrCreate(Sheet sheet, int rowNum) {
        Row r = sheet.getRow(rowNum);
        return r != null ? r : sheet.createRow(rowNum);
    }

    private void populateCell(Cell cell, Object value) {
        if (value instanceof Number)       cell.setCellValue(((Number) value).doubleValue());
        else if (value instanceof Boolean) cell.setCellValue((Boolean) value);
        else if (value != null)            cell.setCellValue(value.toString());
    }

    /** "=SUM(...)" → "SUM(...)", "{=SUM(...)}" → "SUM(...)" */
    private String stripPrefix(String raw, boolean isArrayFormula) {
        if (isArrayFormula) {
            // {=수식} → 내부 수식만 추출
            return raw.substring(2, raw.length() - 1);
        }
        return raw.startsWith("=") ? raw.substring(1) : raw;
    }

    private void guardFormula(String formula) {
        String upper = formula.toUpperCase();
        for (String blocked : BLOCKED_FUNCTIONS) {
            if (upper.contains(blocked)) {
                throw new IllegalArgumentException("사용이 금지된 함수입니다: " + blocked);
            }
        }
    }

    // ─── Result ──────────────────────────────────────────────────────────────

    private Result toResult(CellValue cv) {
        return switch (cv.getCellType()) {
            case NUMERIC -> {
                double d = cv.getNumberValue();
                String val = (d == Math.floor(d) && !Double.isInfinite(d))
                        ? String.valueOf((long) d) : String.valueOf(d);
                yield new Result(val, "NUMBER");
            }
            case STRING  -> new Result(cv.getStringValue(), "STRING");
            case BOOLEAN -> new Result(cv.getBooleanValue() ? "TRUE" : "FALSE", "BOOLEAN");
            case ERROR   -> new Result(FormulaError.forInt(cv.getErrorValue()).getString(), "ERROR");
            default      -> new Result("", "BLANK");
        };
    }

    /**
     * 수식 평가 결과. value는 문자열로 정규화된 값, type은 셀 타입 이름.
     */
    public record Result(String value, String type) {}
}
