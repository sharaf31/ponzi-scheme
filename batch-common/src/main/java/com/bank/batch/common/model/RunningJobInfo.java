package com.bank.batch.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RunningJobInfo {

    private String jobName;
    private Long executionId;
    private Instant startTime;
    private String currentStep;
    private int progress;
    private long readCount;
    private long writeCount;
}
