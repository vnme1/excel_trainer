package com.trainer.excel_trainer.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ParseRequest {

    @NotBlank(message = "text must not be blank")
    @Size(max = 2000)
    private String text; // 비정형 문제 텍스트
}
