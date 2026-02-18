package com.bank.batch.agreement.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "batch_job_registry", schema = "drum")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchJobRegistry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_name", unique = true, nullable = false)
    private String jobName;

    @Column(name = "description")
    private String description;

    @Column(name = "enabled")
    private Boolean enabled;

    @Column(name = "concurrent_threads")
    private Integer concurrentThreads;

    @Column(name = "chunk_size")
    private Integer chunkSize;

    @Column(name = "notification_enabled")
    private Boolean notificationEnabled;

    @Column(name = "email_enabled")
    private Boolean emailEnabled;

    @Column(name = "email_recipients", columnDefinition = "TEXT")
    private String emailRecipients; // Comma-separated email addresses

    @Column(name = "thread_pool_size")
    private Integer threadPoolSize;

    @Column(name = "is_running")
    private Boolean isRunning;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
