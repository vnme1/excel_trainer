package com.trainer.excel_trainer.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;

/**
 * problems.json 역직렬화 전용 DTO.
 * answerValue는 JSON에서 숫자(40, 3800000)나 문자열("보통")이 올 수 있으므로 Object로 받는다.
 */
@Getter
@Setter
public class ProblemDto {

    private String title;
    private String description;

    @JsonProperty("rawData")
    private List<Map<String, Object>> rawData;

    private String correctFormula;

    /** JSON 숫자 → Integer/Long, JSON 문자열 → String 으로 Jackson이 자동 판별 */
    private Object answerValue;

    private Integer difficulty;
    private String category;
}
