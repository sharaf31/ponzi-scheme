package com.bank.batch.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchMetrics {

    private long heapUsedBytes;
    private long heapMaxBytes;
    private double cpuUsage;
    private int activeThreads;
    private long diskFreeBytes;
}
