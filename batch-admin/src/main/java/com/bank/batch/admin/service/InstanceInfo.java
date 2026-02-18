package com.bank.batch.admin.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstanceInfo {
    private String instanceId;
    private String host;
    private int port;
    private String status;
    private Instant registeredAt;
    private Instant lastHeartbeat;
    private Long heapUsedBytes;
    private Long heapMaxBytes;
    private Double cpuUsage;
    private Integer activeThreads;
}
