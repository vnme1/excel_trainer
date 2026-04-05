package com.trainer.excel_trainer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;

/**
 * 프런트엔드에 내려주는 문제 정보.
 * correctFormula / answerValue 는 절대 포함하지 않음 (부정행위 방지).
 */
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProblemResponse {

    private final Long id;
    private final String title;
    private final String description;
    /** JSON 문자열에서 역직렬화된 구조체 — 프런트엔드에서 바로 파싱 가능 */
    private final List<Map<String, Object>> rawData;
    private final Integer difficulty;
    private final String category;
    private final Integer totalProblems; // 목록 조회 시 전체 문제 수 포함
    /** 정답을 입력해야 하는 셀 (예: "F2"). 지문에서 추출. null이면 미지정. */
    private final String answerCell;
}
