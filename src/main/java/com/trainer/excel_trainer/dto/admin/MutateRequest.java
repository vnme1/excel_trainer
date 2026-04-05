package com.trainer.excel_trainer.dto.admin;

import com.trainer.excel_trainer.service.admin.ProblemMutatorService.MutateStrategy;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MutateRequest {

    /**
     * 변주 전략.
     * DATA_ONLY  — rawData 숫자만 ±10~25% 변경
     * THRESHOLD  — 수식 내 임계값 숫자만 변경
     * BOTH       — 두 전략 모두 적용
     */
    @NotNull(message = "strategy는 필수입니다 (DATA_ONLY | THRESHOLD | BOTH)")
    private MutateStrategy strategy;
}
