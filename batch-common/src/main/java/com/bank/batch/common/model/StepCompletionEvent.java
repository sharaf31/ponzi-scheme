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
public class StepCompletionEvent implements BatchEvent {

    private String eventType = "STEP_COMPLETE";
    private String batchId;
    private String instanceId;
    private String jobName;
    private Long executionId;
    private String stepName;
    private Long stepExecutionId;
    private String status;
    private String exitCode;
    private Instant startTime;
    private Instant endTime;
    private Long elapsedTimeMs;
    private long readCount;
    private long writeCount;
    private long skipCount;
    private long rollbackCount;
    private long commitCount;

    @Override
    public String getEventType() {
        return eventType;
    }
}
