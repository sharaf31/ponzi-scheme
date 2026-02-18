package com.bank.batch.agreement.service;

import com.bank.batch.agreement.entity.BatchEvent;
import com.bank.batch.agreement.repository.BatchEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

@Slf4j
@Service
public class BatchEventPublisher {

    private final BatchEventRepository batchEventRepository;

    public BatchEventPublisher(BatchEventRepository batchEventRepository) {
        this.batchEventRepository = batchEventRepository;
    }

    public void publishStartEvent(String jobName, Long jobExecutionId) {
        try {
            BatchEvent event = BatchEvent.builder()
                    .jobName(jobName)
                    .jobExecutionId(jobExecutionId)
                    .eventType("STARTED")
                    .status("RUNNING")
                    .startTime(LocalDateTime.now())
                    .build();

            batchEventRepository.save(event);
            log.info("Published STARTED event for job: {} (executionId: {})", jobName, jobExecutionId);
        } catch (Exception e) {
            log.error("Failed to publish start event: {}", e.getMessage(), e);
        }
    }

    public void publishCompletedEvent(String jobName, Long jobExecutionId, String status,
                                       long recordsProcessed, long recordsFailed,
                                       LocalDateTime startTime, LocalDateTime endTime) {
        try {
            long durationMs = startTime != null && endTime != null
                    ? Duration.between(startTime, endTime).toMillis()
                    : 0L;

            BatchEvent event = BatchEvent.builder()
                    .jobName(jobName)
                    .jobExecutionId(jobExecutionId)
                    .eventType("COMPLETED")
                    .status(status)
                    .recordsProcessed(recordsProcessed)
                    .recordsFailed(recordsFailed)
                    .startTime(startTime)
                    .endTime(endTime)
                    .durationMs(durationMs)
                    .build();

            batchEventRepository.save(event);
            log.info("Published COMPLETED event for job: {} (executionId: {}) - Status: {}, Processed: {}, Failed: {}",
                    jobName, jobExecutionId, status, recordsProcessed, recordsFailed);
        } catch (Exception e) {
            log.error("Failed to publish completed event: {}", e.getMessage(), e);
        }
    }

    public void publishFailedEvent(String jobName, Long jobExecutionId, String errorMessage,
                                    LocalDateTime startTime, LocalDateTime endTime) {
        try {
            long durationMs = startTime != null && endTime != null
                    ? Duration.between(startTime, endTime).toMillis()
                    : 0L;

            BatchEvent event = BatchEvent.builder()
                    .jobName(jobName)
                    .jobExecutionId(jobExecutionId)
                    .eventType("FAILED")
                    .status("FAILED")
                    .errorMessage(errorMessage)
                    .startTime(startTime)
                    .endTime(endTime)
                    .durationMs(durationMs)
                    .build();

            batchEventRepository.save(event);
            log.error("Published FAILED event for job: {} (executionId: {}) - Error: {}",
                    jobName, jobExecutionId, errorMessage);
        } catch (Exception e) {
            log.error("Failed to publish failed event: {}", e.getMessage(), e);
        }
    }

    public void publishStoppedEvent(String jobName, Long jobExecutionId, String reason,
                                     LocalDateTime startTime, LocalDateTime endTime) {
        try {
            long durationMs = startTime != null && endTime != null
                    ? Duration.between(startTime, endTime).toMillis()
                    : 0L;

            BatchEvent event = BatchEvent.builder()
                    .jobName(jobName)
                    .jobExecutionId(jobExecutionId)
                    .eventType("STOPPED")
                    .status("STOPPED")
                    .errorMessage(reason)
                    .startTime(startTime)
                    .endTime(endTime)
                    .durationMs(durationMs)
                    .build();

            batchEventRepository.save(event);
            log.warn("Published STOPPED event for job: {} (executionId: {}) - Reason: {}",
                    jobName, jobExecutionId, reason);
        } catch (Exception e) {
            log.error("Failed to publish stopped event: {}", e.getMessage(), e);
        }
    }
}
