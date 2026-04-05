package com.trainer.excel_trainer.init;

import com.trainer.excel_trainer.entity.ProblemPattern;
import com.trainer.excel_trainer.repository.ProblemPatternRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 컴활 1급 기출 패턴 사전 초기 데이터 적재.
 * patternKey 기준 중복 체크 — 재시작해도 안전.
 */
@Slf4j
@Component
@Order(3)  // DataInitializer(1), AdminInitializer(2) 다음
@RequiredArgsConstructor
public class ProblemPatternInitializer implements ApplicationRunner {

    private final ProblemPatternRepository patternRepository;

    @Override
    public void run(ApplicationArguments args) {
        List<ProblemPattern> seeds = buildSeeds();
        int inserted = 0;
        for (ProblemPattern p : seeds) {
            if (!patternRepository.existsByPatternKey(p.getPatternKey())) {
                patternRepository.save(p);
                inserted++;
            }
        }
        log.info("[PatternInitializer] {} patterns inserted ({} total seeds).", inserted, seeds.size());
    }

    private List<ProblemPattern> buildSeeds() {
        return List.of(
            pattern("INDEX_MATCH_MAX", "INDEX+MATCH+MAX 최댓값 조회", "찾기/참조", 5,
                "=INDEX(이름범위, MATCH(MAX(점수범위), 점수범위, 0))",
                "직원/학생 데이터에서 수치가 가장 높은 행의 다른 컬럼 값을 조회하는 문제. " +
                "rawData에 이름 컬럼(A)과 숫자 컬럼(B)을 포함할 것."),

            pattern("INDEX_MATCH_MIN", "INDEX+MATCH+MIN 최솟값 조회", "찾기/참조", 5,
                "=INDEX(이름범위, MATCH(MIN(점수범위), 점수범위, 0))",
                "수치가 가장 낮은 행의 다른 컬럼 값을 조회. " +
                "rawData 구성은 INDEX_MATCH_MAX와 동일."),

            pattern("INDEX_MATCH_2D", "INDEX+MATCH 2차원 조회", "찾기/참조", 5,
                "=INDEX(데이터범위, MATCH(조회값, 행기준범위, 0), MATCH(열기준값, 헤더범위, 0))",
                "행과 열 모두 MATCH로 찾는 2차원 참조 문제. " +
                "4개 이상의 컬럼(사번/코드, 이름, 부서, 수치)을 포함할 것."),

            pattern("COUNTIF", "COUNTIF 조건 건수", "수학/통계", 3,
                "=COUNTIF(범위, 조건)",
                "특정 조건(>=80, '영업부' 등)에 맞는 항목 개수를 구하는 문제. " +
                "숫자 또는 문자열 조건 둘 다 가능."),

            pattern("SUMIF", "SUMIF 조건부 합계", "수학/통계", 3,
                "=SUMIF(조건범위, 조건, 합산범위)",
                "부서·지역 등 문자열 조건에 맞는 숫자 합계 문제. " +
                "조건 컬럼과 합산 컬럼을 분리할 것."),

            pattern("AVERAGEIF", "AVERAGEIF 조건부 평균", "수학/통계", 3,
                "=AVERAGEIF(조건범위, 조건, 평균범위)",
                "SUMIF와 유사하나 평균을 구하는 문제."),

            pattern("IF_NESTED", "중첩 IF 등급 분류", "논리/통계", 4,
                "=IF(조건1, 결과1, IF(조건2, 결과2, 결과3))",
                "점수·등급·평가 등 다단계 분기 문제. " +
                "3단계 이상 분기를 포함하고 첫 번째 데이터 행에 대해 답을 구할 것."),

            pattern("VLOOKUP", "VLOOKUP 세로 조회", "찾기/참조", 3,
                "=VLOOKUP(조회값, 범위, 열번호, FALSE)",
                "코드·ID를 기준으로 테이블 오른쪽 컬럼을 조회. " +
                "FALSE(정확히 일치) 사용 필수."),

            pattern("RANK", "RANK 순위 산출", "수학/통계", 3,
                "=RANK(값, 범위, 0)",
                "특정 값이 범위 내에서 몇 위인지 구하는 문제. " +
                "0=내림차순 순위. 첫 번째 데이터 행의 순위를 구할 것."),

            pattern("SUMPRODUCT", "SUMPRODUCT 다중 조건 집계", "수학/통계", 5,
                "=SUMPRODUCT((조건범위1=조건1)*(조건범위2=조건2)*합산범위)",
                "배열 수식 대용으로 SUMPRODUCT로 다중 AND 조건 합계를 구하는 고급 문제. " +
                "지역+제품, 부서+직급 등 2개 조건 조합을 사용할 것.")
        );
    }

    private ProblemPattern pattern(String key, String name, String category, int difficulty,
                                   String formulaTemplate, String promptHint) {
        ProblemPattern p = new ProblemPattern();
        p.setPatternKey(key);
        p.setName(name);
        p.setCategory(category);
        p.setDifficulty(difficulty);
        p.setFormulaTemplate(formulaTemplate);
        p.setPromptHint(promptHint);
        p.setDescription(name + " 패턴을 사용하는 컴활 1급 계산작업 문제");
        p.setActive(true);
        return p;
    }
}
