package com.bank.batch.admin.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "batch_instances")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchInstance {

    @Id
    private String instanceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    @ToString.Exclude
    private RegisteredBatch batch;

    private String host;

    private int port;

    @Enumerated(EnumType.STRING)
    private InstanceStatus status;

    private Instant registeredAt;

    private Instant lastHeartbeat;

    private Long heapUsedBytes;

    private Long heapMaxBytes;

    private Double cpuUsage;

    private Integer activeThreads;

    public enum InstanceStatus {
        RUNNING, STOPPED, UNREACHABLE, UNKNOWN
    }

    public String getBaseUrl() {
        return "http://" + host + ":" + port;
    }
}
