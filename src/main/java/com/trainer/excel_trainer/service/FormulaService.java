package com.trainer.excel_trainer.service;

import com.trainer.excel_trainer.dto.FormulaRequest;
import com.trainer.excel_trainer.dto.FormulaResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Set;

@Service
public class FormulaService {

    // Formulas that could exfiltrate data or cause harm are blocked
    private static final Set<String> BLOCKED_PREFIXES = Set.of(
            "HYPERLINK", "WEBSERVICE", "ENCODEURL", "FILTERXML"
    );

    public FormulaResponse evaluate(FormulaRequest request) {
        String raw = request.getFormula().trim();

        // Strip leading '=' if present (users naturally type =SUM(...))
        String formula = raw.startsWith("=") ? raw.substring(1) : raw;

        validateFormula(formula);

        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            Cell cell = row.createCell(0);
            cell.setCellFormula(formula);

            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            CellValue cellValue = evaluator.evaluate(cell);

            return toResponse(raw, cellValue);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create workbook", e);
        } catch (Exception e) {
            // POI throws various runtime exceptions for invalid formulas
            throw new IllegalArgumentException("Invalid formula: " + e.getMessage(), e);
        }
    }

    private void validateFormula(String formula) {
        String upper = formula.toUpperCase();
        for (String blocked : BLOCKED_PREFIXES) {
            if (upper.contains(blocked)) {
                throw new IllegalArgumentException("Formula contains a blocked function: " + blocked);
            }
        }
    }

    private FormulaResponse toResponse(String originalFormula, CellValue cellValue) {
        return switch (cellValue.getCellType()) {
            case NUMERIC -> new FormulaResponse(
                    originalFormula,
                    formatNumeric(cellValue.getNumberValue()),
                    "NUMBER"
            );
            case STRING -> new FormulaResponse(originalFormula, cellValue.getStringValue(), "STRING");
            case BOOLEAN -> new FormulaResponse(
                    originalFormula,
                    String.valueOf(cellValue.getBooleanValue()).toUpperCase(),
                    "BOOLEAN"
            );
            case ERROR -> new FormulaResponse(
                    originalFormula,
                    FormulaError.forInt(cellValue.getErrorValue()).getString(),
                    "ERROR"
            );
            default -> new FormulaResponse(originalFormula, "", "BLANK");
        };
    }

    private String formatNumeric(double value) {
        // Return integer string when the value has no fractional part
        if (value == Math.floor(value) && !Double.isInfinite(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }
}
