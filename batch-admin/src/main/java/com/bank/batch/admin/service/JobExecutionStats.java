package com.bank.batch.admin.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobExecutionStats {
    private String batchId;
    private long totalExecutions;
    private long completedCount;
    private long failedCount;
    private double successRate;
}
