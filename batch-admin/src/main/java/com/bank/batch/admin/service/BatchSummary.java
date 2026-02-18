package com.bank.batch.admin.service;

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
public class BatchSummary {
    private String batchId;
    private int instanceCount;
    private int runningInstanceCount;
    private String overallStatus;
    private Instant lastSeenAt;
    private List<String> jobNames;
    private List<String> capabilities;
}
