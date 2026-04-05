package com.trainer.excel_trainer.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GenerateBatchRequest {

    @NotNull(message = "patternId는 필수입니다")
    private Long patternId;

    /** 생성할 문제 수 (1–50) */
    @NotNull(message = "count는 필수입니다")
    @Min(value = 1,  message = "최소 1개 이상 생성해야 합니다")
    @Max(value = 50, message = "한 번에 최대 50개까지 생성 가능합니다")
    private Integer count;
}
