package com.trainer.excel_trainer.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 컴활 1급 기출 패턴 사전.
 * 각 패턴은 LLM 문제 생성 시 프롬프트 컨텍스트로 사용된다.
 */
@Entity
@Table(name = "problem_patterns")
@Getter
@Setter
@NoArgsConstructor
public class ProblemPattern {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 패턴 식별 키 (예: INDEX_MATCH_MAX) — unique */
    @Column(nullable = false, unique = true)
    private String patternKey;

    /** 사람이 읽을 수 있는 패턴명 */
    @Column(nullable = false)
    private String name;

    /** 패턴 설명 */
    @Column(columnDefinition = "TEXT")
    private String description;

    /**
     * 수식 템플릿 (사람용 예시).
     * 예: =INDEX(이름범위, MATCH(MAX(점수범위), 점수범위, 0))
     */
    @Column(columnDefinition = "TEXT")
    private String formulaTemplate;

    /**
     * LLM에게 전달할 추가 힌트.
     * 데이터 구조, 주의사항 등을 자연어로 기술.
     */
    @Column(columnDefinition = "TEXT")
    private String promptHint;

    @Column(nullable = false)
    private String category;

    /** 기본 난이도 (1–5) */
    @Column(nullable = false)
    private Integer difficulty;

    /** false 이면 generate-batch 대상에서 제외 */
    @Column(nullable = false)
    private boolean active = true;
}
