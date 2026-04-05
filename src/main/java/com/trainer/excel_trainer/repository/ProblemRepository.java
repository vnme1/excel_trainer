package com.trainer.excel_trainer.repository;

import com.trainer.excel_trainer.entity.Problem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

    boolean existsByTitle(String title);

    /** 동일한 지문(description) 중복 여부 확인 */
    boolean existsByDescription(String description);
}
