package com.trainer.excel_trainer.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class FormulaResponse {

    private final String formula;
    private final String result;
    private final String resultType;  // "NUMBER", "STRING", "BOOLEAN", "ERROR"
}
