package com.trainer.excel_trainer.service;

import com.trainer.excel_trainer.dto.FormulaRequest;
import com.trainer.excel_trainer.dto.FormulaResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 독립 수식 평가 서비스 (FormulaController용).
 * 셀 데이터 없이 수식 자체의 계산 결과만 반환한다.
 * 실제 POI 워크북 처리는 PoiFormulaEvaluator에 위임한다.
 */
@Service
@RequiredArgsConstructor
public class FormulaService {

    private final PoiFormulaEvaluator evaluator;

    public FormulaResponse evaluate(FormulaRequest request) {
        String raw = request.getFormula().trim();
        try {
            PoiFormulaEvaluator.Result result = evaluator.evaluate(raw);
            return new FormulaResponse(raw, result.value(), result.type());
        } catch (IllegalArgumentException e) {
            throw e; // 금지 함수, 수식 오류 → 컨트롤러 핸들러로 전달
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid formula: " + e.getMessage(), e);
        }
    }
}
