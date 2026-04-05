package com.trainer.excel_trainer.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellReference;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Apache POI 수식 평가 공용 컴포넌트.
 * ExcelScoringService와 ProblemMutatorService가 공유한다.
 */
@Component
@RequiredArgsConstructor
public class PoiFormulaEvaluator {

    private static final int FORMULA_ROW = 99;
    private static final int FORMULA_COL = 26; // AA100

    private final ObjectMapper objectMapper;

    public String evaluate(String formula, String rawDataJson) throws Exception {
        List<Map<String, Object>> rows = objectMapper.readValue(rawDataJson, new TypeReference<>() {});
        return evaluate(formula, rows);
    }

    public String evaluate(String formula, List<Map<String, Object>> rows) throws Exception {
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();

            for (Map<String, Object> rowMap : rows) {
                for (Map.Entry<String, Object> entry : rowMap.entrySet()) {
                    CellReference ref = new CellReference(entry.getKey());
                    Row row = getOrCreate(sheet, ref.getRow());
                    populateCell(row.createCell(ref.getCol()), entry.getValue());
                }
            }

            Cell fc = getOrCreate(sheet, FORMULA_ROW).createCell(FORMULA_COL);
            fc.setCellFormula(formula.startsWith("=") ? formula.substring(1) : formula);

            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            return extract(evaluator.evaluate(fc));
        }
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    private Row getOrCreate(Sheet sheet, int rowNum) {
        Row r = sheet.getRow(rowNum);
        return r != null ? r : sheet.createRow(rowNum);
    }

    private void populateCell(Cell cell, Object value) {
        if (value instanceof Number)       cell.setCellValue(((Number) value).doubleValue());
        else if (value instanceof Boolean) cell.setCellValue((Boolean) value);
        else if (value != null)            cell.setCellValue(value.toString());
    }

    private String extract(CellValue cv) {
        return switch (cv.getCellType()) {
            case NUMERIC -> {
                double d = cv.getNumberValue();
                yield (d == Math.floor(d) && !Double.isInfinite(d))
                        ? String.valueOf((long) d) : String.valueOf(d);
            }
            case STRING  -> cv.getStringValue();
            case BOOLEAN -> cv.getBooleanValue() ? "TRUE" : "FALSE";
            case ERROR   -> "ERROR:" + cv.getErrorValue();
            default      -> "";
        };
    }
}
