package com.bank.batch.admin.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "job_execution_log", indexes = {
    @Index(name = "idx_job_exec_batch", columnList = "batchId"),
    @Index(name = "idx_job_exec_status", columnList = "status"),
    @Index(name = "idx_job_exec_time", columnList = "startTime")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobExecutionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String batchId;

    private String instanceId;

    private String jobName;

    private Long executionId;

    @Enumerated(EnumType.STRING)
    private JobStatus status;

    private Instant startTime;

    private Instant endTime;

    private Long elapsedTimeMs;

    private Long readCount;

    private Long writeCount;

    private Long skipCount;

    private Long rollbackCount;

    @Column(columnDefinition = "TEXT")
    private String exitMessage;

    @Column(columnDefinition = "TEXT")
    private String failureException;

    private String exitCode;

    public enum JobStatus {
        STARTED, COMPLETED, FAILED, STOPPED, ABANDONED, UNKNOWN
    }
}
