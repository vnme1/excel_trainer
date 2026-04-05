package com.trainer.excel_trainer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FormulaRequest {

    @NotBlank(message = "formula must not be blank")
    @Size(max = 1000, message = "formula must not exceed 1000 characters")
    private String formula;
}
