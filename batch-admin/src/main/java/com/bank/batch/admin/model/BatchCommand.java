package com.bank.batch.admin.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "batch_commands", indexes = {
    @Index(name = "idx_batch_cmd_batch", columnList = "batchId"),
    @Index(name = "idx_batch_cmd_status", columnList = "status"),
    @Index(name = "idx_batch_cmd_created", columnList = "createdAt")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchCommand {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String batchId;

    private String instanceId;

    private Long executionId;

    @Enumerated(EnumType.STRING)
    private CommandType type;

    @Enumerated(EnumType.STRING)
    private CommandStatus status;

    private Instant createdAt;

    private Instant executedAt;

    @Column(columnDefinition = "TEXT")
    private String result;

    private String requestedBy;

    public enum CommandType {
        STOP, RESTART, PAUSE, RESUME, ABANDON
    }

    public enum CommandStatus {
        PENDING, SENT, SUCCESS, FAILED, TIMEOUT
    }
}
