package com.trainer.excel_trainer.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "problems")
@Getter
@Setter
@NoArgsConstructor
public class Problem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    /** rawData JSON 배열을 문자열로 직렬화하여 저장 */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String rawData;

    @Column(nullable = false)
    private String correctFormula;

    /** 숫자·문자열 모두 수용하기 위해 String으로 통일 */
    @Column(nullable = false)
    private String answerValue;

    @Column(nullable = false)
    private Integer difficulty;

    @Column(nullable = false)
    private String category;
}
