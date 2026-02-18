package com.bank.batch.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.batch.core.ExitStatus;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobCompletionEvent implements BatchEvent {

    private String eventType = "JOB_COMPLETE";
    private String batchId;
    private String instanceId;
    private String jobName;
    private Long executionId;
    private String status;
    private String exitCode;
    private String exitDescription;
    private Instant startTime;
    private Instant endTime;
    private Long elapsedTimeMs;
    private long totalReadCount;
    private long totalWriteCount;
    private long totalSkipCount;
    private long totalRollbackCount;
    private List<StepSummary> stepSummaries;
    private String failureException;

    @Override
    public String getEventType() {
        return eventType;
    }
}
