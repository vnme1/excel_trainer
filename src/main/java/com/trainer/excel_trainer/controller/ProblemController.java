package com.trainer.excel_trainer.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trainer.excel_trainer.dto.ProblemResponse;
import com.trainer.excel_trainer.dto.ScoreResponse;
import com.trainer.excel_trainer.dto.SubmitRequest;
import com.trainer.excel_trainer.entity.Problem;
import com.trainer.excel_trainer.repository.ProblemRepository;
import com.trainer.excel_trainer.service.ExcelScoringService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
public class ProblemController {

    private final ExcelScoringService scoringService;
    private final ProblemRepository problemRepository;
    private final ObjectMapper objectMapper;

    /** GET /api/problems — 전체 문제 목록 (정답 미포함) */
    @GetMapping
    public ResponseEntity<List<ProblemResponse>> list() {
        long total = problemRepository.count();
        List<ProblemResponse> list = problemRepository.findAll().stream()
                .map(p -> toResponse(p, (int) total))
                .toList();
        return ResponseEntity.ok(list);
    }

    /** GET /api/problems/{id} — 문제 상세 (정답 미포함) */
    @GetMapping("/{id}")
    public ResponseEntity<ProblemResponse> get(@PathVariable Long id) {
        Problem p = problemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("문제를 찾을 수 없습니다: " + id));
        return ResponseEntity.ok(toResponse(p, (int) problemRepository.count()));
    }

    /** POST /api/problems/{id}/submit */
    @PostMapping("/{id}/submit")
    public ResponseEntity<ScoreResponse> submit(
            @PathVariable Long id,
            @Valid @RequestBody SubmitRequest request) {
        return ResponseEntity.ok(scoringService.score(id, request));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(NoSuchElementException ex) {
        return ResponseEntity.status(404).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    // ─── Helper ──────────────────────────────────────────────────────────────

    /** 지문에서 정답 셀 위치 추출. 예: "F2 셀에 구하시오" → "F2" */
    private static final Pattern ANSWER_CELL_RE =
            Pattern.compile("([A-Z]\\d{1,3})\\s*셀에");

    private String extractAnswerCell(String description) {
        if (description == null) return null;
        Matcher m = ANSWER_CELL_RE.matcher(description);
        return m.find() ? m.group(1) : null;
    }

    private ProblemResponse toResponse(Problem p, int total) {
        try {
            List<Map<String, Object>> rawData = objectMapper.readValue(
                    p.getRawData(), new TypeReference<>() {});
            return ProblemResponse.builder()
                    .id(p.getId())
                    .title(p.getTitle())
                    .description(p.getDescription())
                    .rawData(rawData)
                    .difficulty(p.getDifficulty())
                    .category(p.getCategory())
                    .totalProblems(total)
                    .answerCell(extractAnswerCell(p.getDescription()))
                    .build();
        } catch (Exception e) {
            throw new IllegalStateException("rawData 역직렬화 실패: " + p.getId(), e);
        }
    }
}
