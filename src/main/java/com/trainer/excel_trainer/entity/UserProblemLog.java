package com.trainer.excel_trainer.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_problem_logs", indexes = {
    @Index(name = "idx_log_user_id", columnList = "userId"),
    @Index(name = "idx_log_user_problem", columnList = "userId, problem_id")
})
@Getter
@Setter
@NoArgsConstructor
public class UserProblemLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 개인정보 최소화 원칙:
     * 실명·이메일 대신 프런트엔드가 localStorage에서 생성한 익명 UUID만 저장.
     */
    @Column(nullable = false, length = 36)
    private String userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "problem_id", nullable = false)
    private Problem problem;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String submittedFormula;

    @Column(nullable = false)
    private boolean correct;

    @Column
    private Long elapsedMs;

    /** 해당 사용자가 이 문제에 시도한 누적 순번 */
    @Column(nullable = false)
    private int attemptNumber;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
