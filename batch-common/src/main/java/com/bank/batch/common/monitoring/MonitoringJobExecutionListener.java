package com.bank.batch.common.monitoring;

import com.bank.batch.common.logging.SplunkForwarder;
import com.bank.batch.common.model.*;
import com.bank.batch.common.notification.NotificationClient;
import com.bank.batch.common.registry.BatchRegistryClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.batch.core.StepExecution;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

@Slf4j
public class MonitoringJobExecutionListener implements JobExecutionListener {

    private final BatchRegistryClient registryClient;
    private final NotificationClient notificationClient;
    private final SplunkForwarder splunkForwarder;

    public MonitoringJobExecutionListener(
            BatchRegistryClient registryClient,
            NotificationClient notificationClient,
            SplunkForwarder splunkForwarder) {
        this.registryClient = registryClient;
        this.notificationClient = notificationClient;
        this.splunkForwarder = splunkForwarder;
    }

    @Override
    public void beforeJob(JobExecution jobExecution) {
        log.info("Job '{}' starting with execution ID: {}",
            jobExecution.getJobInstance().getJobName(),
            jobExecution.getId());

        JobStartEvent event = JobStartEvent.builder()
            .eventType("JOB_START")
            .batchId(registryClient != null ? registryClient.getBatchId() : "unknown")
            .instanceId(registryClient != null ? registryClient.getInstanceId() : "unknown")
            .jobName(jobExecution.getJobInstance().getJobName())
            .executionId(jobExecution.getId())
            .parameters(convertParameters(jobExecution.getJobParameters().toProperties()))
            .startTime(jobExecution.getStartTime() != null ?
                jobExecution.getStartTime().toInstant(ZoneOffset.UTC) : Instant.now())
            .build();

        if (registryClient != null) {
            registryClient.reportJobStart(event);
        }
        splunkForwarder.forward(event);
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        Instant startTime = jobExecution.getStartTime() != null ?
            jobExecution.getStartTime().toInstant(ZoneOffset.UTC) : Instant.now();
        Instant endTime = jobExecution.getEndTime() != null ?
            jobExecution.getEndTime().toInstant(ZoneOffset.UTC) : Instant.now();
        long elapsedMs = Duration.between(startTime, endTime).toMillis();

        log.info("Job '{}' completed with status: {} (elapsed: {}ms)",
            jobExecution.getJobInstance().getJobName(),
            jobExecution.getStatus(),
            elapsedMs);

        JobCompletionEvent event = JobCompletionEvent.builder()
            .eventType("JOB_COMPLETE")
            .batchId(registryClient != null ? registryClient.getBatchId() : "unknown")
            .instanceId(registryClient != null ? registryClient.getInstanceId() : "unknown")
            .jobName(jobExecution.getJobInstance().getJobName())
            .executionId(jobExecution.getId())
            .status(jobExecution.getStatus().name())
            .exitCode(jobExecution.getExitStatus().getExitCode())
            .exitDescription(jobExecution.getExitStatus().getExitDescription())
            .startTime(startTime)
            .endTime(endTime)
            .elapsedTimeMs(elapsedMs)
            .totalReadCount(getTotalReadCount(jobExecution))
            .totalWriteCount(getTotalWriteCount(jobExecution))
            .totalSkipCount(getTotalSkipCount(jobExecution))
            .totalRollbackCount(getTotalRollbackCount(jobExecution))
            .stepSummaries(buildStepSummaries(jobExecution))
            .failureException(getFailureException(jobExecution))
            .build();

        if (registryClient != null) {
            registryClient.reportJobCompletion(event);
        }
        splunkForwarder.forward(event);

        // Send notifications
        if (notificationClient != null) {
            if (jobExecution.getStatus() == BatchStatus.FAILED) {
                notificationClient.sendFailureNotification(event);
            } else if (shouldNotifyOnSuccess(jobExecution)) {
                notificationClient.sendSuccessNotification(event);
            }
        }
    }

    private java.util.Map<String, String> convertParameters(Properties properties) {
        return properties.entrySet().stream()
            .collect(Collectors.toMap(
                e -> e.getKey().toString(),
                e -> e.getValue().toString()
            ));
    }

    private List<StepSummary> buildStepSummaries(JobExecution jobExecution) {
        return jobExecution.getStepExecutions().stream()
            .map(step -> {
                Instant stepStart = step.getStartTime() != null ?
                    step.getStartTime().toInstant(ZoneOffset.UTC) : Instant.now();
                Instant stepEnd = step.getEndTime() != null ?
                    step.getEndTime().toInstant(ZoneOffset.UTC) : Instant.now();

                return StepSummary.builder()
                    .stepName(step.getStepName())
                    .status(step.getStatus().name())
                    .readCount(step.getReadCount())
                    .writeCount(step.getWriteCount())
                    .skipCount(step.getSkipCount())
                    .rollbackCount(step.getRollbackCount())
                    .elapsedTimeMs(Duration.between(stepStart, stepEnd).toMillis())
                    .exitCode(step.getExitStatus().getExitCode())
                    .exitDescription(step.getExitStatus().getExitDescription())
                    .build();
            })
            .collect(Collectors.toList());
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

    private long getTotalSkipCount(JobExecution execution) {
        return execution.getStepExecutions().stream()
            .mapToLong(StepExecution::getSkipCount)
            .sum();
    }

    private long getTotalRollbackCount(JobExecution execution) {
        return execution.getStepExecutions().stream()
            .mapToLong(StepExecution::getRollbackCount)
            .sum();
    }

    private String getFailureException(JobExecution jobExecution) {
        for (Throwable exception : jobExecution.getAllFailureExceptions()) {
            StringWriter sw = new StringWriter();
            exception.printStackTrace(new PrintWriter(sw));
            return sw.toString();
        }
        return null;
    }

    private boolean shouldNotifyOnSuccess(JobExecution jobExecution) {
        // Could be made configurable via properties
        return false;
    }
}
