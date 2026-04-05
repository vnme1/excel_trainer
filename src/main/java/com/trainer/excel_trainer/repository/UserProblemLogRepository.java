package com.trainer.excel_trainer.repository;

import com.trainer.excel_trainer.entity.UserProblemLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserProblemLogRepository extends JpaRepository<UserProblemLog, Long> {

    int countByUserIdAndProblemId(String userId, Long problemId);

    /** N+1 방지: Problem을 즉시 페치 */
    @Query("SELECT l FROM UserProblemLog l JOIN FETCH l.problem WHERE l.userId = :userId")
    List<UserProblemLog> findAllByUserIdWithProblem(@Param("userId") String userId);
}
