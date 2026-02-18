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
public class BatchDetails {
    private String batchId;
    private String description;
    private List<String> capabilities;
    private List<String> jobNames;
    private List<InstanceInfo> instances;
    private String overallStatus;
    private Instant firstRegisteredAt;
    private Instant lastSeenAt;
}
