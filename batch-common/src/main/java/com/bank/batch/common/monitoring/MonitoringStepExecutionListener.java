package com.bank.batch.common.monitoring;

import com.bank.batch.common.logging.SplunkForwarder;
import com.bank.batch.common.model.StepCompletionEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.beans.factory.annotation.Value;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

@Slf4j
public class MonitoringStepExecutionListener implements StepExecutionListener {

    private final SplunkForwarder splunkForwarder;

    @Value("${spring.application.name:unknown-batch}")
    private String batchId;

    @Value("${batch.instance.id:unknown}")
    private String instanceId;

    public MonitoringStepExecutionListener(SplunkForwarder splunkForwarder) {
        this.splunkForwarder = splunkForwarder;
    }

    @Override
    public void beforeStep(StepExecution stepExecution) {
        log.info("Step '{}' starting (job execution: {})",
            stepExecution.getStepName(),
            stepExecution.getJobExecutionId());
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        Instant startTime = stepExecution.getStartTime() != null ?
            stepExecution.getStartTime().toInstant(ZoneOffset.UTC) : Instant.now();
        Instant endTime = stepExecution.getEndTime() != null ?
            stepExecution.getEndTime().toInstant(ZoneOffset.UTC) : Instant.now();
        long elapsedMs = Duration.between(startTime, endTime).toMillis();

        log.info("Step '{}' completed - Status: {}, Read: {}, Write: {}, Skip: {}, Elapsed: {}ms",
            stepExecution.getStepName(),
            stepExecution.getStatus(),
            stepExecution.getReadCount(),
            stepExecution.getWriteCount(),
            stepExecution.getSkipCount(),
            elapsedMs);

        StepCompletionEvent event = StepCompletionEvent.builder()
            .eventType("STEP_COMPLETE")
            .batchId(batchId)
            .instanceId(instanceId)
            .jobName(stepExecution.getJobExecution().getJobInstance().getJobName())
            .executionId(stepExecution.getJobExecutionId())
            .stepName(stepExecution.getStepName())
            .stepExecutionId(stepExecution.getId())
            .status(stepExecution.getStatus().name())
            .exitCode(stepExecution.getExitStatus().getExitCode())
            .startTime(startTime)
            .endTime(endTime)
            .elapsedTimeMs(elapsedMs)
            .readCount(stepExecution.getReadCount())
            .writeCount(stepExecution.getWriteCount())
            .skipCount(stepExecution.getSkipCount())
            .rollbackCount(stepExecution.getRollbackCount())
            .commitCount((int) stepExecution.getCommitCount())
            .build();

        splunkForwarder.forward(event);

        return stepExecution.getExitStatus();
    }
}
