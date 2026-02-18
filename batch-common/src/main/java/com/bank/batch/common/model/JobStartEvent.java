package com.bank.batch.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobStartEvent implements BatchEvent {

    private String eventType = "JOB_START";
    private String batchId;
    private String instanceId;
    private String jobName;
    private Long executionId;
    private Map<String, String> parameters;
    private Instant startTime;

    @Override
    public String getEventType() {
        return eventType;
    }
}
