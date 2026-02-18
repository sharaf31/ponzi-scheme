package com.bank.batch.agreement.listener;

import com.bank.batch.agreement.entity.BatchJobRegistry;
import com.bank.batch.agreement.repository.AgreementRecordRepository;
import com.bank.batch.agreement.repository.BadRecordRepository;
import com.bank.batch.agreement.service.BatchEventPublisher;
import com.bank.batch.agreement.service.BatchRegistryService;
import com.bank.batch.agreement.service.EmailNotificationService;
import com.bank.batch.agreement.service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
public class AgreementJobExecutionListener implements JobExecutionListener {

    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;
    private final BatchEventPublisher batchEventPublisher;
    private final BatchRegistryService batchRegistryService;
    private final AgreementRecordRepository agreementRecordRepository;
    private final BadRecordRepository badRecordRepository;

    public AgreementJobExecutionListener(
            NotificationService notificationService,
            EmailNotificationService emailNotificationService,
            BatchEventPublisher batchEventPublisher,
            BatchRegistryService batchRegistryService,
            AgreementRecordRepository agreementRecordRepository,
            BadRecordRepository badRecordRepository) {
        this.notificationService = notificationService;
        this.emailNotificationService = emailNotificationService;
        this.batchEventPublisher = batchEventPublisher;
        this.batchRegistryService = batchRegistryService;
        this.agreementRecordRepository = agreementRecordRepository;
        this.badRecordRepository = badRecordRepository;
    }

    @Override
    public void beforeJob(JobExecution jobExecution) {
        log.info("Starting Agreement Processing Job - Execution ID: {}", jobExecution.getId());

        // Register the job if not already registered
        batchRegistryService.registerJob(
                "agreementProcessingJob",
                "Process agreement files with API integration and Kafka publishing",
                4, // concurrent threads
                100, // chunk size
                5 // thread pool size
        );

        // Check if job is enabled
        if (!batchRegistryService.isJobEnabled("agreementProcessingJob")) {
            log.warn("Job is disabled in registry. Job will still run but may need to be enabled.");
        }

        // Mark job as running
        batchRegistryService.markJobAsRunning("agreementProcessingJob", true);

        // Get job configuration for email
        BatchJobRegistry jobConfig = batchRegistryService.getJobConfig("agreementProcessingJob");

        // Publish start event to Admin framework
        batchEventPublisher.publishStartEvent("agreementProcessingJob", jobExecution.getId());

        // Send start notification
        notificationService.notifyJobStart("agreementProcessingJob", jobExecution.getId());

        // Send email notification if enabled
        emailNotificationService.sendJobStartNotification(
                jobConfig,
                "agreementProcessingJob",
                jobExecution.getId()
        );
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        Long jobExecutionId = jobExecution.getId();
        BatchStatus status = jobExecution.getStatus();

        // Mark job as not running
        batchRegistryService.markJobAsRunning("agreementProcessingJob", false);

        // Count successful and failed records
        long recordsProcessed = agreementRecordRepository.findByJobExecutionId(jobExecutionId).size();
        long recordsFailed = badRecordRepository.findByJobExecutionId(jobExecutionId).size();

        // Get timestamps (Spring Batch 5.x uses LocalDateTime directly)
        LocalDateTime startTime = jobExecution.getStartTime();
        LocalDateTime endTime = jobExecution.getEndTime();

        log.info("Agreement Processing Job completed - Execution ID: {}", jobExecutionId);
        log.info("Status: {}", status);
        log.info("Records Processed: {}", recordsProcessed);
        log.info("Records Failed: {}", recordsFailed);

        // Get job configuration for email
        BatchJobRegistry jobConfig = batchRegistryService.getJobConfig("agreementProcessingJob");

        // Send completion notification
        if (status == BatchStatus.COMPLETED) {
            // Publish completed event to Admin framework
            batchEventPublisher.publishCompletedEvent(
                    "agreementProcessingJob",
                    jobExecutionId,
                    status.toString(),
                    recordsProcessed,
                    recordsFailed,
                    startTime,
                    endTime
            );

            // Send log notification
            notificationService.notifyJobCompletion(
                    "agreementProcessingJob",
                    jobExecutionId,
                    status.toString(),
                    recordsProcessed,
                    recordsFailed
            );

            // Send email notification if enabled
            emailNotificationService.sendJobCompletionNotification(
                    jobConfig,
                    "agreementProcessingJob",
                    jobExecutionId,
                    status.toString(),
                    recordsProcessed,
                    recordsFailed
            );

        } else if (status == BatchStatus.FAILED) {
            String errorMessage = jobExecution.getAllFailureExceptions().isEmpty()
                    ? "Unknown error"
                    : jobExecution.getAllFailureExceptions().get(0).getMessage();

            // Publish failed event to Admin framework
            batchEventPublisher.publishFailedEvent(
                    "agreementProcessingJob",
                    jobExecutionId,
                    errorMessage,
                    startTime,
                    endTime
            );

            // Send log notification
            notificationService.notifyJobFailure(
                    "agreementProcessingJob",
                    jobExecutionId,
                    errorMessage
            );

            // Send email notification if enabled
            emailNotificationService.sendJobFailureNotification(
                    jobConfig,
                    "agreementProcessingJob",
                    jobExecutionId,
                    errorMessage
            );

        } else if (status == BatchStatus.STOPPED) {
            String reason = "Job was stopped by user or system";

            // Publish stopped event to Admin framework
            batchEventPublisher.publishStoppedEvent(
                    "agreementProcessingJob",
                    jobExecutionId,
                    reason,
                    startTime,
                    endTime
            );

            // Send email notification if enabled
            emailNotificationService.sendJobStoppedNotification(
                    jobConfig,
                    "agreementProcessingJob",
                    jobExecutionId,
                    reason
            );
        }
    }
}
