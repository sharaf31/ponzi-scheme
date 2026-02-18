package com.bank.batch.common.registry;

import com.bank.batch.common.config.BatchRegistryProperties;
import com.bank.batch.common.model.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.explore.JobExplorer;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.OperatingSystemMXBean;
import java.nio.file.FileStore;
import java.nio.file.FileSystems;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

@Slf4j
public class BatchHeartbeat {

    private final BatchRegistryClient registryClient;
    private final JobExplorer jobExplorer;
    private final BatchRegistryProperties properties;
    private final MemoryMXBean memoryMXBean;
    private final OperatingSystemMXBean osMXBean;
    private final AtomicBoolean metadataWarningLogged = new AtomicBoolean(false);

    public BatchHeartbeat(
            BatchRegistryClient registryClient,
            JobExplorer jobExplorer,
            BatchRegistryProperties properties) {
        this.registryClient = registryClient;
        this.jobExplorer = jobExplorer;
        this.properties = properties;
        this.memoryMXBean = ManagementFactory.getMemoryMXBean();
        this.osMXBean = ManagementFactory.getOperatingSystemMXBean();
    }

    public void sendHeartbeat() {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            HeartbeatPayload payload = HeartbeatPayload.builder()
                .batchId(registryClient.getBatchId())
                .instanceId(registryClient.getInstanceId())
                .timestamp(Instant.now())
                .runningJobs(getRunningJobs())
                .metrics(collectMetrics())
                .health(checkHealth())
                .build();

            registryClient.sendHeartbeat(payload);
        } catch (Exception e) {
            // Catch ALL exceptions so a transient error (network blip, NPE, etc.)
            // never permanently cancels this scheduled task.
            log.warn("Failed to send heartbeat (will retry on next interval): {}", e.getMessage());
        }
    }

    private List<RunningJobInfo> getRunningJobs() {
        try {
            // findRunningJobExecutions() requires a non-null job name.
            // Iterate over all registered job names to collect running executions.
            return jobExplorer.getJobNames().stream()
                    .flatMap(jobName -> jobExplorer.findRunningJobExecutions(jobName).stream())
                    .map(execution -> {
                        StepExecution currentStep = execution.getStepExecutions().stream()
                                .filter(step -> step.getStatus().isRunning())
                                .findFirst()
                                .orElse(null);

                        return new RunningJobInfo(
                                execution.getJobInstance().getJobName(),
                                execution.getId(),
                                execution.getStartTime() != null ? execution.getStartTime().toInstant(ZoneOffset.UTC) : null,
                                currentStep != null ? currentStep.getStepName() : null,
                                calculateProgress(execution),
                                currentStep != null ? currentStep.getReadCount() : 0,
                                currentStep != null ? currentStep.getWriteCount() : 0
                        );
                    })
                    .collect(Collectors.toList());
        } catch (Exception e) {
            if (isBatchMetadataSqlError(e)) {
                if (metadataWarningLogged.compareAndSet(false, true)) {
                    log.warn(
                        "Spring Batch metadata tables are not accessible for heartbeat job lookup. " +
                        "Heartbeat will continue without running-jobs details until metadata is available: {}",
                        e.getMessage()
                    );
                } else {
                    log.debug("Skipping running-jobs lookup for heartbeat due to metadata SQL error: {}", e.getMessage());
                }
            } else {
                log.warn("Could not retrieve running jobs for heartbeat: {}", e.getMessage());
            }
            return Collections.emptyList();
        }
    }

    private boolean isBatchMetadataSqlError(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains("BATCH_JOB_INSTANCE")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private String getCurrentStep(JobExecution execution) {
        return execution.getStepExecutions().stream()
            .filter(step -> step.getEndTime() == null)
            .findFirst()
            .map(StepExecution::getStepName)
            .orElse("unknown");
    }

    private int calculateProgress(JobExecution execution) {
        Collection<StepExecution> steps = execution.getStepExecutions();
        if (steps.isEmpty()) {
            return 0;
        }

        long completed = steps.stream()
            .filter(step -> step.getEndTime() != null)
            .count();

        return (int) ((completed * 100) / steps.size());
    }

    private long getTotalReadCount(JobExecution execution) {
        return execution.getStepExecutions().stream()
            .mapToLong(StepExecution::getReadCount)
            .sum();
    }

    private long getTotalWriteCount(JobExecution execution) {
        return execution.getStepExecutions().stream()
            .mapToLong(StepExecution::getWriteCount)
            .sum();
    }

    private BatchMetrics collectMetrics() {
        return BatchMetrics.builder()
            .heapUsedBytes(memoryMXBean.getHeapMemoryUsage().getUsed())
            .heapMaxBytes(memoryMXBean.getHeapMemoryUsage().getMax())
            .cpuUsage(osMXBean.getSystemLoadAverage())
            .activeThreads(Thread.activeCount())
            .diskFreeBytes(getDiskFreeSpace())
            .build();
    }

    private long getDiskFreeSpace() {
        try {
            FileStore store = FileSystems.getDefault().getFileStores().iterator().next();
            return store.getUsableSpace();
        } catch (Exception e) {
            return -1;
        }
    }

    private HealthStatus checkHealth() {
        Map<String, HealthStatus.ComponentHealth> components = new HashMap<>();
        HealthStatus.Status overall = HealthStatus.Status.UP;

        // Check memory
        long heapUsed = memoryMXBean.getHeapMemoryUsage().getUsed();
        long heapMax = memoryMXBean.getHeapMemoryUsage().getMax();
        double memoryUsage = (double) heapUsed / heapMax;

        if (memoryUsage > 0.9) {
            components.put("memory", HealthStatus.ComponentHealth.builder()
                .status(HealthStatus.Status.DOWN)
                .message("Memory usage critical: " + (int)(memoryUsage * 100) + "%")
                .build());
            overall = HealthStatus.Status.DOWN;
        } else if (memoryUsage > 0.8) {
            components.put("memory", HealthStatus.ComponentHealth.builder()
                .status(HealthStatus.Status.DEGRADED)
                .message("Memory usage high: " + (int)(memoryUsage * 100) + "%")
                .build());
            if (overall != HealthStatus.Status.DOWN) {
                overall = HealthStatus.Status.DEGRADED;
            }
        } else {
            components.put("memory", HealthStatus.ComponentHealth.builder()
                .status(HealthStatus.Status.UP)
                .message("Memory usage normal: " + (int)(memoryUsage * 100) + "%")
                .build());
        }

        return HealthStatus.builder()
            .status(overall)
            .components(components)
            .build();
    }
}
