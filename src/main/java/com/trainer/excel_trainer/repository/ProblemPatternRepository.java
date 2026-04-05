package com.trainer.excel_trainer.repository;

import com.trainer.excel_trainer.entity.ProblemPattern;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProblemPatternRepository extends JpaRepository<ProblemPattern, Long> {

    boolean existsByPatternKey(String patternKey);

    List<ProblemPattern> findAllByActiveTrue();
}
