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
public class BatchRegistration {

    private String batchId;
    private String instanceId;
    private String host;
    private int port;
    private String description;
    private List<String> capabilities;
    private List<JobInfo> jobs;
    private BatchStatus status;
    private Instant registeredAt;
}
