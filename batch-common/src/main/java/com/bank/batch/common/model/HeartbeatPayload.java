package com.bank.batch.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HeartbeatPayload {

    private String batchId;
    private String instanceId;
    private Instant timestamp;
    private List<RunningJobInfo> runningJobs;
    private BatchMetrics metrics;
    private HealthStatus health;
}
