package com.trainer.excel_trainer.dto.admin;

import java.util.List;
import java.util.Map;

/**
 * 관리자 전용 문제 응답 DTO.
 * 일반 ProblemResponse와 달리 correctFormula, answerValue를 포함한다.
 */
public record AdminProblemDto(
        Long id,
        String title,
        String description,
        List<Map<String, Object>> rawData,
        String correctFormula,
        String answerValue,
        Integer difficulty,
        String category
) {}
