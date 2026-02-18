package com.bank.batch.agreement.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "agreement_records", schema = "drum")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgreementRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "agreement", columnDefinition = "TEXT")
    private String agreement;

    @Column(name = "time", columnDefinition = "TEXT")
    private String time;

    @Column(name = "name", columnDefinition = "TEXT")
    private String name;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "job_execution_id")
    private Long jobExecutionId;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
