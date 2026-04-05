package com.trainer.excel_trainer.controller;

import com.trainer.excel_trainer.dto.FormulaRequest;
import com.trainer.excel_trainer.dto.FormulaResponse;
import com.trainer.excel_trainer.service.FormulaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/formula")
@RequiredArgsConstructor
public class FormulaController {

    private final FormulaService formulaService;

    /**
     * POST /api/formula/evaluate
     * Body: { "formula": "=SUM(1,2,3)" }
     * Returns the computed result and its type.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<FormulaResponse> evaluate(@Valid @RequestBody FormulaRequest request) {
        FormulaResponse response = formulaService.evaluate(request);
        return ResponseEntity.ok(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadFormula(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}
