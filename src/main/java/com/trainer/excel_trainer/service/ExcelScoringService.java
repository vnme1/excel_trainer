package com.trainer.excel_trainer.service;

import com.trainer.excel_trainer.dto.ScoreResponse;
import com.trainer.excel_trainer.dto.SubmitRequest;
import com.trainer.excel_trainer.entity.Problem;
import com.trainer.excel_trainer.entity.UserProblemLog;
import com.trainer.excel_trainer.repository.ProblemRepository;
import com.trainer.excel_trainer.repository.UserProblemLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.formula.FormulaParseException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

/**
 * 수식 채점 서비스.
 * POI 워크북 생성·평가는 PoiFormulaEvaluator에 위임한다.
 * 이 클래스는 채점 로직(정답 비교, 힌트 생성, 로그 저장)만 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExcelScoringService {

    private final ProblemRepository        problemRepository;
    private final UserProblemLogRepository logRepository;
    private final PoiFormulaEvaluator      evaluator;

    @Transactional
    public ScoreResponse score(Long problemId, SubmitRequest request) {
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new NoSuchElementException("문제를 찾을 수 없습니다: " + problemId));

        String rawFormula = request.getFormula().trim();
        boolean isArray   = rawFormula.startsWith("{=") && rawFormula.endsWith("}");

        ScoreResponse response;
        boolean correct = false;

        try {
            PoiFormulaEvaluator.Result result =
                    evaluator.evaluate(rawFormula, problem.getRawData(), isArray);

            correct  = normalize(result.value()).equals(normalize(problem.getAnswerValue()));
            response = correct
                    ? ScoreResponse.builder()
                        .correct(true)
                        .submittedFormula(rawFormula)
                        .resultValue(result.value())
                        .message("정답입니다! 잘 하셨습니다.")
                        .build()
                    : ScoreResponse.builder()
                        .correct(false)
                        .submittedFormula(rawFormula)
                        .resultValue(result.value())
                        .expectedValue(problem.getAnswerValue())
                        .message("오답입니다. 다시 시도해보세요.")
                        .hint(buildHint(result.value(), problem.getAnswerValue()))
                        .build();

        } catch (FormulaParseException e) {
            log.debug("Formula parse error problemId={}: {}", problemId, e.getMessage());
            response = errorResponse(rawFormula, translateParseError(e.getMessage()));
        } catch (IllegalArgumentException e) {
            response = errorResponse(rawFormula, e.getMessage());
        } catch (Exception e) {
            log.warn("Scoring error problemId={}", problemId, e);
            response = errorResponse(rawFormula, "수식 계산 중 오류: " + e.getClass().getSimpleName());
        }

        saveLog(request, problem, rawFormula, correct);
        return response;
    }

    // ─── Log ─────────────────────────────────────────────────────────────────

    private void saveLog(SubmitRequest req, Problem problem, String formula, boolean correct) {
        try {
            int attempt = logRepository.countByUserIdAndProblemId(req.getUserId(), problem.getId()) + 1;

            UserProblemLog entry = new UserProblemLog();
            entry.setUserId(req.getUserId());
            entry.setProblem(problem);
            entry.setSubmittedFormula(formula);
            entry.setCorrect(correct);
            entry.setElapsedMs(req.getElapsedMs());
            entry.setAttemptNumber(attempt);

            logRepository.save(entry);
        } catch (Exception e) {
            log.warn("Failed to save problem log for userId={}", req.getUserId(), e);
        }
    }

    // ─── Scoring helpers ─────────────────────────────────────────────────────

    private String normalize(String value) {
        if (value == null) return "";
        String s = value.trim();
        try {
            double d = Double.parseDouble(s);
            return (d == Math.floor(d) && !Double.isInfinite(d))
                    ? String.valueOf((long) d) : String.valueOf(d);
        } catch (NumberFormatException e) {
            return s.toLowerCase();
        }
    }

    private String buildHint(String computed, String expected) {
        try {
            double c  = Double.parseDouble(computed);
            double ex = Double.parseDouble(expected);
            return String.format("계산 결과가 정답보다 %.0f %s.", Math.abs(c - ex), c > ex ? "큽니다" : "작습니다");
        } catch (NumberFormatException e) {
            return "결과값의 형식이나 범위를 다시 확인해보세요.";
        }
    }

    // ─── Error translation ───────────────────────────────────────────────────

    private static ScoreResponse errorResponse(String formula, String hint) {
        return ScoreResponse.builder()
                .correct(false).submittedFormula(formula)
                .message("수식에 오류가 있습니다.").hint(hint).build();
    }

    private String translateParseError(String msg) {
        if (msg == null) return "수식 구문 오류입니다.";
        String m = msg.toLowerCase();
        if (m.contains("too few"))      return "인수가 부족합니다. 괄호 안 인수 개수를 확인해주세요.";
        if (m.contains("too many"))     return "인수가 너무 많습니다. 불필요한 쉼표를 제거해주세요.";
        if (m.contains("unrecognized")) return "함수명을 찾을 수 없습니다. 철자를 확인해주세요.";
        if (m.contains("unexpected") || m.contains("mismatched"))
                                        return "괄호가 맞지 않습니다. 여는/닫는 괄호를 확인해주세요.";
        return "수식 구문 오류: " + msg;
    }
}
