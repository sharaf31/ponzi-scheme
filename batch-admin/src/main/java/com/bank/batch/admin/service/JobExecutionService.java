package com.bank.batch.admin.service;

import com.bank.batch.admin.model.JobExecutionLog;
import com.bank.batch.admin.repository.JobExecutionLogRepository;
import com.bank.batch.common.model.JobCompletionEvent;
import com.bank.batch.common.model.JobStartEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobExecutionService {

    private final JobExecutionLogRepository executionLogRepository;

    @Transactional
    public JobExecutionLog recordJobStart(JobStartEvent event) {
        JobExecutionLog logEntry = JobExecutionLog.builder()
            .batchId(event.getBatchId())
            .instanceId(event.getInstanceId())
            .jobName(event.getJobName())
            .executionId(event.getExecutionId())
            .status(JobExecutionLog.JobStatus.STARTED)
            .startTime(event.getStartTime())
            .build();

        return executionLogRepository.save(logEntry);
    }

    @Transactional
    public JobExecutionLog recordJobCompletion(JobCompletionEvent event) {
        JobExecutionLog logEntry = executionLogRepository
            .findByBatchIdAndExecutionId(event.getBatchId(), event.getExecutionId())
            .orElseGet(() -> JobExecutionLog.builder()
                .batchId(event.getBatchId())
                .instanceId(event.getInstanceId())
                .jobName(event.getJobName())
                .executionId(event.getExecutionId())
                .startTime(event.getStartTime())
                .build());

        logEntry.setStatus(mapStatus(event.getStatus()));
        logEntry.setEndTime(event.getEndTime());
        logEntry.setElapsedTimeMs(event.getElapsedTimeMs());
        logEntry.setReadCount(event.getTotalReadCount());
        logEntry.setWriteCount(event.getTotalWriteCount());
        logEntry.setSkipCount(event.getTotalSkipCount());
        logEntry.setRollbackCount(event.getTotalRollbackCount());
        logEntry.setExitCode(event.getExitCode());
        logEntry.setExitMessage(event.getExitDescription());

        if (event.getFailureException() != null) {
            logEntry.setFailureException(event.getFailureException());
        }

        return executionLogRepository.save(logEntry);
    }

    public Page<JobExecutionLog> getExecutions(
            String batchId,
            String jobName,
            JobExecutionLog.JobStatus status,
            Pageable pageable) {

        if (jobName != null && status != null) {
            return executionLogRepository.findByBatchIdAndJobNameAndStatus(batchId, jobName, status, pageable);
        } else if (jobName != null) {
            return executionLogRepository.findByBatchIdAndJobName(batchId, jobName, pageable);
        } else if (status != null) {
            return executionLogRepository.findByBatchIdAndStatus(batchId, status, pageable);
        } else {
            return executionLogRepository.findByBatchId(batchId, pageable);
        }
    }

    public List<JobExecutionLog> getRunningJobs() {
        return executionLogRepository.findRunningJobs();
    }

    public JobExecutionStats getStats(String batchId) {
        long totalExecutions = executionLogRepository.countByBatchId(batchId);
        long completedCount = executionLogRepository.countByBatchIdAndStatus(batchId, JobExecutionLog.JobStatus.COMPLETED);
        long failedCount = executionLogRepository.countByBatchIdAndStatus(batchId, JobExecutionLog.JobStatus.FAILED);

        return JobExecutionStats.builder()
            .batchId(batchId)
            .totalExecutions(totalExecutions)
            .completedCount(completedCount)
            .failedCount(failedCount)
            .successRate(totalExecutions > 0 ? (double) completedCount / totalExecutions * 100 : 0)
            .build();
    }

    private JobExecutionLog.JobStatus mapStatus(String status) {
        try {
            return JobExecutionLog.JobStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            return JobExecutionLog.JobStatus.UNKNOWN;
        }
    }
}
