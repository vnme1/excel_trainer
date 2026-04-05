package com.trainer.excel_trainer.service.admin;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trainer.excel_trainer.entity.Problem;
import com.trainer.excel_trainer.repository.ProblemRepository;
import com.trainer.excel_trainer.service.PoiFormulaEvaluator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 기존 문제를 변형하여 새 문제를 생성한다.
 *
 * 변주 전략:
 *   DATA_ONLY   — rawData의 숫자 값만 ±10~25% 변경 (수식 유지)
 *   THRESHOLD   — 수식 안의 숫자 리터럴도 함께 교체 (예: >=80 → >=90)
 *   BOTH        — 두 전략 모두 적용
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProblemMutatorService {

    private static final Pattern NUMERIC_LITERAL =
            Pattern.compile("(?<=[\">,=<(+\\-*/\\s])(-?\\d+(?:\\.\\d+)?)(?=[\">,=<)\\s])");

    private final ProblemRepository problemRepository;
    private final PoiFormulaEvaluator poiEvaluator;
    private final ObjectMapper objectMapper;
    private final Random rnd = new Random();

    @Transactional
    public Problem mutate(Long problemId, MutateStrategy strategy) {
        Problem origin = problemRepository.findById(problemId)
                .orElseThrow(() -> new NoSuchElementException("문제 없음: " + problemId));

        List<Map<String, Object>> rawData = parseRawData(origin.getRawData());
        String formula = origin.getCorrectFormula();

        if (strategy == MutateStrategy.DATA_ONLY || strategy == MutateStrategy.BOTH) {
            rawData = mutateNumericData(rawData);
        }
        if (strategy == MutateStrategy.THRESHOLD || strategy == MutateStrategy.BOTH) {
            formula = mutateFormulaThresholds(formula);
        }

        String newRawDataJson = toJson(rawData);
        String newAnswer      = recalculate(formula, newRawDataJson);

        Problem variant = new Problem();
        variant.setTitle(origin.getTitle() + " [변형" + rnd.nextInt(100) + "]");
        variant.setDescription(origin.getDescription());
        variant.setRawData(newRawDataJson);
        variant.setCorrectFormula(formula);
        variant.setAnswerValue(newAnswer);
        variant.setDifficulty(origin.getDifficulty());
        variant.setCategory(origin.getCategory());

        return problemRepository.save(variant);
    }

    // ─── rawData 수치 변이 ────────────────────────────────────────────────────

    private List<Map<String, Object>> mutateNumericData(List<Map<String, Object>> rows) {
        List<Map<String, Object>> result = new ArrayList<>();
        boolean firstRow = true; // 헤더 행은 건드리지 않음

        for (Map<String, Object> row : rows) {
            if (firstRow) { result.add(row); firstRow = false; continue; }

            Map<String, Object> mutated = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : row.entrySet()) {
                mutated.put(e.getKey(), mutateValue(e.getValue()));
            }
            result.add(mutated);
        }
        return result;
    }

    private Object mutateValue(Object value) {
        if (value instanceof Integer v) return applyDelta(v, v * 0.1, 1);
        if (value instanceof Long v)    return (long) applyDelta(v.intValue(), v * 0.1, 1);
        if (value instanceof Double v)  return Math.round(applyDelta(v.intValue(), v * 0.1, 1) * 10.0) / 10.0;
        return value; // 문자열 등은 변경 안 함
    }

    private int applyDelta(int base, double range, int minDelta) {
        int delta = (int) (minDelta + Math.abs(range) * (0.1 + rnd.nextDouble() * 0.15));
        return rnd.nextBoolean() ? base + delta : Math.max(0, base - delta);
    }

    // ─── 수식 내 숫자 리터럴 변이 (임계값 교체) ──────────────────────────────

    String mutateFormulaThresholds(String formula) {
        Matcher m = NUMERIC_LITERAL.matcher(formula);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            double orig = Double.parseDouble(m.group(1));
            // 임계값 범주 (0~200) 내 숫자만 교체, 나머지(0, 1 같은 MATCH type 등)는 유지
            if (orig > 1 && orig < 200) {
                int mutated = (int) (orig * (0.85 + rnd.nextDouble() * 0.3)); // ±15%
                mutated = Math.max(1, (int) Math.round(mutated / 5.0) * 5);   // 5 단위 반올림
                m.appendReplacement(sb, Matcher.quoteReplacement(
                        formula.substring(m.start(), m.start(1))
                        + mutated
                        + formula.substring(m.end(1), m.end())
                ));
            } else {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group()));
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }

    // ─── 재계산 ───────────────────────────────────────────────────────────────

    private String recalculate(String formula, String rawDataJson) {
        try {
            return poiEvaluator.evaluate(formula, rawDataJson);
        } catch (Exception e) {
            log.warn("[Mutator] Recalculation failed: {}", e.getMessage());
            return "계산필요";
        }
    }

    // ─── 유틸 ─────────────────────────────────────────────────────────────────

    private List<Map<String, Object>> parseRawData(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalStateException("rawData 파싱 실패", e);
        }
    }

    private String toJson(List<Map<String, Object>> data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            throw new IllegalStateException("rawData 직렬화 실패", e);
        }
    }

    public enum MutateStrategy {
        DATA_ONLY,   // rawData 숫자만 변경
        THRESHOLD,   // 수식 임계값만 변경
        BOTH         // 둘 다
    }
}
