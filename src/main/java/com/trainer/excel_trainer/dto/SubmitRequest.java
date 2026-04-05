package com.trainer.excel_trainer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SubmitRequest {

    @NotBlank(message = "formula must not be blank")
    @Size(max = 1000, message = "formula must not exceed 1000 characters")
    private String formula;

    /**
     * 익명 사용자 식별자: 프런트엔드의 localStorage에서 생성된 UUID.
     * 실명·이메일 등 개인정보를 서버로 전송하지 않는다.
     */
    @NotBlank(message = "userId must not be blank")
    @Size(max = 36, message = "userId must be a valid UUID")
    private String userId;

    /** 수식 입력 소요 시간 (밀리초, 선택) */
    private Long elapsedMs;
}
