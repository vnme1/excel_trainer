package com.trainer.excel_trainer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AnalyticsResponse {

    private final String userId;
    private final int totalAttempts;
    private final List<CategoryStats> categories;
    private final String weakestCategory;
    private final String suggestion;
}
