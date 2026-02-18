package com.bank.batch.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StepSummary {

    private String stepName;
    private String status;
    private long readCount;
    private long writeCount;
    private long skipCount;
    private long rollbackCount;
    private long elapsedTimeMs;
    private String exitCode;
    private String exitDescription;
}
