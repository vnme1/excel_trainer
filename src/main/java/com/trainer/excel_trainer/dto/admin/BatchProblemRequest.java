package com.trainer.excel_trainer.dto.admin;

import com.trainer.excel_trainer.dto.ProblemDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class BatchProblemRequest {

    @NotEmpty(message = "problems 목록은 비어 있을 수 없습니다")
    @Size(max = 100, message = "한 번에 최대 100개까지 등록 가능합니다")
    private List<@Valid ProblemDto> problems;
}
