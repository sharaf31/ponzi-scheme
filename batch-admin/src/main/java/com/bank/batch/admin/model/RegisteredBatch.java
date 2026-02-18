package com.bank.batch.admin.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "registered_batches")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisteredBatch {

    @Id
    private String batchId;

    private String description;

    @ElementCollection
    @CollectionTable(name = "batch_capabilities", joinColumns = @JoinColumn(name = "batch_id"))
    @Column(name = "capability")
    @Builder.Default
    private List<String> capabilities = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "batch_job_names", joinColumns = @JoinColumn(name = "batch_id"))
    @Column(name = "job_name")
    @Builder.Default
    private List<String> jobNames = new ArrayList<>();

    @OneToMany(mappedBy = "batch", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<BatchInstance> instances = new ArrayList<>();

    private Instant firstRegisteredAt;

    private Instant lastSeenAt;

    @Enumerated(EnumType.STRING)
    private OverallStatus overallStatus;

    public enum OverallStatus {
        HEALTHY, DEGRADED, DOWN, UNKNOWN
    }

    public void addInstance(BatchInstance instance) {
        instances.add(instance);
        instance.setBatch(this);
    }

    public void removeInstance(BatchInstance instance) {
        instances.remove(instance);
        instance.setBatch(null);
    }
}
