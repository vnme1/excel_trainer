package com.trainer.excel_trainer.entity;

import com.trainer.excel_trainer.entity.converter.CellDataConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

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

    /**
     * 셀 데이터: CellDataConverter가 DB의 JSON 문자열을 자동으로 변환한다.
     * 코드 어디에서도 objectMapper.readValue/writeValueAsString을 직접 호출하지 않는다.
     */
    @Convert(converter = CellDataConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    private List<Map<String, Object>> rawData;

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
