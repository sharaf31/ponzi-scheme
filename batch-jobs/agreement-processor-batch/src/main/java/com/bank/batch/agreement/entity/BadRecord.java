package com.bank.batch.agreement.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "bad_records", schema = "drum")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BadRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "raw_data", columnDefinition = "TEXT")
    private String rawData;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "error_type")
    private String errorType;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "job_execution_id")
    private Long jobExecutionId;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
