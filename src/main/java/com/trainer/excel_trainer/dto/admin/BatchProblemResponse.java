package com.trainer.excel_trainer.dto.admin;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class BatchProblemResponse {

    /** 실제로 저장된 문제 수 */
    private final int savedCount;

    /** 중복 또는 오류로 건너뛴 문제 수 */
    private final int skippedCount;

    /** 저장된 문제 ID 목록 */
    private final List<Long> savedIds;

    /**
     * 건너뛴 항목의 사유 목록.
     * 형식: "DUPLICATE_TITLE: <title>" 또는 "DUPLICATE_DESC: <앞 50자>"
     */
    private final List<String> skippedReasons;
}
