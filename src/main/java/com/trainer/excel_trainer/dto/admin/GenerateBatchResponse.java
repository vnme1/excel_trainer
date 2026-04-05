package com.trainer.excel_trainer.dto.admin;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class GenerateBatchResponse {

    private final int requestedCount;

    /** LLM 호출 성공 수 */
    private final int generatedCount;

    /** 중복 없이 실제 DB에 저장된 수 */
    private final int savedCount;

    /** 중복으로 건너뛴 수 */
    private final int skippedCount;

    /** LLM 오류 또는 검증 실패 수 */
    private final int failedCount;

    private final List<Long> savedIds;

    /** 실패/스킵 사유 목록 */
    private final List<String> issues;
}
