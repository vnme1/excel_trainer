package com.trainer.excel_trainer.controller;

import com.trainer.excel_trainer.dto.AnalyticsResponse;
import com.trainer.excel_trainer.service.AnalyticsService;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
@Validated
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    /**
     * GET /api/analytics?userId={anonymousUUID}
     * 취약 카테고리 분석 결과와 학습 제안을 반환한다.
     */
    @GetMapping
    public ResponseEntity<AnalyticsResponse> analyze(
            @RequestParam @NotBlank String userId) {
        return ResponseEntity.ok(analyticsService.analyze(userId));
    }
}
