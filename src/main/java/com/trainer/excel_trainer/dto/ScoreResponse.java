package com.trainer.excel_trainer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ScoreResponse {

    private final boolean correct;
    private final String submittedFormula;
    private final String resultValue;   // 사용자 수식의 실제 계산 결과
    private final String expectedValue; // 오답일 때만 포함 (정답 노출 최소화)
    private final String message;       // "정답입니다!" / "오답입니다."
    private final String hint;          // 오답 시 사용자 친화적 오류 설명
}
