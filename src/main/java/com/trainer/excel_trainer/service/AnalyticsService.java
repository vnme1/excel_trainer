package com.trainer.excel_trainer.service;

import com.trainer.excel_trainer.dto.AnalyticsResponse;
import com.trainer.excel_trainer.dto.CategoryStats;
import com.trainer.excel_trainer.entity.UserProblemLog;
import com.trainer.excel_trainer.repository.UserProblemLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final UserProblemLogRepository logRepository;

    public AnalyticsResponse analyze(String userId) {
        List<UserProblemLog> logs = logRepository.findAllByUserIdWithProblem(userId);

        if (logs.isEmpty()) {
            return AnalyticsResponse.builder()
                    .userId(userId)
                    .totalAttempts(0)
                    .categories(List.of())
                    .suggestion("아직 풀이 기록이 없습니다. 문제를 먼저 풀어보세요!")
                    .build();
        }

        // 카테고리별 [전체 시도, 정답] 집계
        Map<String, long[]> acc = new LinkedHashMap<>();
        for (UserProblemLog log : logs) {
            String cat = log.getProblem().getCategory();
            acc.computeIfAbsent(cat, k -> new long[]{0L, 0L});
            acc.get(cat)[0]++;
            if (log.isCorrect()) acc.get(cat)[1]++;
        }

        List<CategoryStats> stats = acc.entrySet().stream()
                .map(e -> {
                    long total   = e.getValue()[0];
                    long correct = e.getValue()[1];
                    double rate  = Math.round((double) correct / total * 1000) / 10.0; // 소수점 1자리
                    return new CategoryStats(
                            e.getKey(), total, correct, rate, buildMessage(e.getKey(), rate));
                })
                .sorted(Comparator.comparingDouble(CategoryStats::getAccuracyRate))
                .collect(Collectors.toList());

        CategoryStats weakest = stats.get(0);
        String suggestion = buildSuggestion(weakest);

        return AnalyticsResponse.builder()
                .userId(userId)
                .totalAttempts(logs.size())
                .categories(stats)
                .weakestCategory(weakest.getCategory())
                .suggestion(suggestion)
                .build();
    }

    private String buildMessage(String category, double rate) {
        if (rate >= 80) return category + " 정답률이 " + rate + "%로 우수합니다.";
        if (rate >= 50) return category + " 정답률이 " + rate + "%입니다. 조금 더 연습해보세요.";
        return category + " 정답률이 " + rate + "%로 낮습니다. 집중 연습이 필요합니다.";
    }

    private String buildSuggestion(CategoryStats weakest) {
        return String.format(
                "'%s' 함수 문제 정답률이 %.1f%%로 가장 낮습니다. 관련 문제를 더 풀어보세요!",
                weakest.getCategory(), weakest.getAccuracyRate());
    }
}
