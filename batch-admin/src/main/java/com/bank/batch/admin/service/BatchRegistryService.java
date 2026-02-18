package com.bank.batch.admin.service;

import com.bank.batch.admin.model.BatchInstance;
import com.bank.batch.admin.model.RegisteredBatch;
import com.bank.batch.admin.repository.BatchInstanceRepository;
import com.bank.batch.admin.repository.RegisteredBatchRepository;
import com.bank.batch.common.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BatchRegistryService {

    private final RegisteredBatchRepository batchRepository;
    private final BatchInstanceRepository instanceRepository;

    private static final Duration HEARTBEAT_TIMEOUT = Duration.ofMinutes(2);

    @Transactional
    public RegisteredBatch register(BatchRegistration registration) {
        RegisteredBatch batch = batchRepository.findById(registration.getBatchId())
            .orElseGet(() -> RegisteredBatch.builder()
                .batchId(registration.getBatchId())
                .firstRegisteredAt(Instant.now())
                .build());

        // Update batch info
        batch.setCapabilities(registration.getCapabilities());
        batch.setJobNames(registration.getJobs().stream()
            .map(JobInfo::getName)
            .collect(Collectors.toList()));
        batch.setLastSeenAt(Instant.now());
        batch.setOverallStatus(RegisteredBatch.OverallStatus.HEALTHY);

        // Create or update instance
        BatchInstance instance = batch.getInstances().stream()
            .filter(i -> i.getInstanceId().equals(registration.getInstanceId()))
            .findFirst()
            .orElseGet(() -> {
                BatchInstance newInstance = BatchInstance.builder()
                    .instanceId(registration.getInstanceId())
                    .registeredAt(Instant.now())
                    .build();
                batch.addInstance(newInstance);
                return newInstance;
            });

        instance.setHost(registration.getHost());
        instance.setPort(registration.getPort());
        instance.setStatus(BatchInstance.InstanceStatus.RUNNING);
        instance.setLastHeartbeat(Instant.now());

        return batchRepository.save(batch);
    }

    @Transactional
    public void deregisterInstance(String batchId, String instanceId) {
        batchRepository.findById(batchId).ifPresent(batch -> {
            batch.getInstances().removeIf(i -> i.getInstanceId().equals(instanceId));
            
            if (batch.getInstances().isEmpty()) {
                batch.setOverallStatus(RegisteredBatch.OverallStatus.DOWN);
            }
            
            batchRepository.save(batch);
        });

        log.info("Deregistered instance {} from batch {}", instanceId, batchId);
    }

    @Transactional
    public void processHeartbeat(HeartbeatPayload payload) {
        instanceRepository.findById(payload.getInstanceId()).ifPresent(instance -> {
            instance.setLastHeartbeat(Instant.now());
            instance.setStatus(BatchInstance.InstanceStatus.RUNNING);

            if (payload.getMetrics() != null) {
                instance.setHeapUsedBytes(payload.getMetrics().getHeapUsedBytes());
                instance.setHeapMaxBytes(payload.getMetrics().getHeapMaxBytes());
                instance.setCpuUsage(payload.getMetrics().getCpuUsage());
                instance.setActiveThreads(payload.getMetrics().getActiveThreads());
            }

            instanceRepository.save(instance);

            // Update batch last seen
            if (instance.getBatch() != null) {
                instance.getBatch().setLastSeenAt(Instant.now());
                batchRepository.save(instance.getBatch());
            }
        });
    }

    public List<BatchSummary> getAllBatchSummaries() {
        return batchRepository.findAllWithInstances().stream()
            .map(this::toBatchSummary)
            .collect(Collectors.toList());
    }

    public Optional<BatchDetails> getBatchDetails(String batchId) {
        return batchRepository.findById(batchId)
            .map(this::toBatchDetails);
    }

    @Scheduled(fixedRate = 60000) // Every minute
    @Transactional
    public void checkStaleInstances() {
        Instant threshold = Instant.now().minus(HEARTBEAT_TIMEOUT);
        List<BatchInstance> staleInstances = instanceRepository.findStaleInstances(threshold);

        for (BatchInstance instance : staleInstances) {
            if (instance.getStatus() != BatchInstance.InstanceStatus.UNREACHABLE) {
                log.warn("Instance {} of batch {} is unreachable (last heartbeat: {})",
                    instance.getInstanceId(),
                    instance.getBatch().getBatchId(),
                    instance.getLastHeartbeat());

                instance.setStatus(BatchInstance.InstanceStatus.UNREACHABLE);
                instanceRepository.save(instance);

                // Update batch overall status
                updateBatchOverallStatus(instance.getBatch());
            }
        }
    }

    private void updateBatchOverallStatus(RegisteredBatch batch) {
        long runningCount = batch.getInstances().stream()
            .filter(i -> i.getStatus() == BatchInstance.InstanceStatus.RUNNING)
            .count();

        if (runningCount == 0) {
            batch.setOverallStatus(RegisteredBatch.OverallStatus.DOWN);
        } else if (runningCount < batch.getInstances().size()) {
            batch.setOverallStatus(RegisteredBatch.OverallStatus.DEGRADED);
        } else {
            batch.setOverallStatus(RegisteredBatch.OverallStatus.HEALTHY);
        }

        batchRepository.save(batch);
    }

    private BatchSummary toBatchSummary(RegisteredBatch batch) {
        return BatchSummary.builder()
            .batchId(batch.getBatchId())
            .instanceCount(batch.getInstances().size())
            .runningInstanceCount((int) batch.getInstances().stream()
                .filter(i -> i.getStatus() == BatchInstance.InstanceStatus.RUNNING)
                .count())
            .overallStatus(batch.getOverallStatus().name())
            .lastSeenAt(batch.getLastSeenAt())
            .jobNames(batch.getJobNames())
            .capabilities(batch.getCapabilities())
            .build();
    }

    private BatchDetails toBatchDetails(RegisteredBatch batch) {
        return BatchDetails.builder()
            .batchId(batch.getBatchId())
            .description(batch.getDescription())
            .capabilities(batch.getCapabilities())
            .jobNames(batch.getJobNames())
            .instances(batch.getInstances().stream()
                .map(this::toInstanceInfo)
                .collect(Collectors.toList()))
            .overallStatus(batch.getOverallStatus().name())
            .firstRegisteredAt(batch.getFirstRegisteredAt())
            .lastSeenAt(batch.getLastSeenAt())
            .build();
    }

    private InstanceInfo toInstanceInfo(BatchInstance instance) {
        return InstanceInfo.builder()
            .instanceId(instance.getInstanceId())
            .host(instance.getHost())
            .port(instance.getPort())
            .status(instance.getStatus().name())
            .registeredAt(instance.getRegisteredAt())
            .lastHeartbeat(instance.getLastHeartbeat())
            .heapUsedBytes(instance.getHeapUsedBytes())
            .heapMaxBytes(instance.getHeapMaxBytes())
            .cpuUsage(instance.getCpuUsage())
            .activeThreads(instance.getActiveThreads())
            .build();
    }
}
