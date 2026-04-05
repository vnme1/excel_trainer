package com.trainer.excel_trainer.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class CategoryStats {

    private final String category;
    private final long totalAttempts;
    private final long correctAttempts;
    private final double accuracyRate; // 0.0 ~ 100.0
    private final String message;      // 사용자 친화 메시지
}
