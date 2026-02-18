package com.bank.batch.agreement.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class NotificationService {

    @Value("${batch.notification.enabled:true}")
    private boolean notificationEnabled;

    @Value("${batch.notification.log.enabled:true}")
    private boolean logNotificationEnabled;

    public void notifyJobStart(String jobName, Long jobExecutionId) {
        if (!notificationEnabled) {
            return;
        }

        if (logNotificationEnabled) {
            log.info("====================================================");
            log.info("BATCH JOB STARTED: {} (Execution ID: {})", jobName, jobExecutionId);
            log.info("====================================================");
        }

        // Add email notification logic here if needed
    }

    public void notifyJobCompletion(String jobName, Long jobExecutionId, String status,
                                     long recordsProcessed, long recordsFailed) {
        if (!notificationEnabled) {
            return;
        }

        if (logNotificationEnabled) {
            log.info("====================================================");
            log.info("BATCH JOB COMPLETED: {}", jobName);
            log.info("Execution ID: {}", jobExecutionId);
            log.info("Status: {}", status);
            log.info("Records Processed: {}", recordsProcessed);
            log.info("Records Failed: {}", recordsFailed);
            log.info("====================================================");
        }

        // Add email notification logic here if needed
    }

    public void notifyJobFailure(String jobName, Long jobExecutionId, String errorMessage) {
        if (!notificationEnabled) {
            return;
        }

        if (logNotificationEnabled) {
            log.error("====================================================");
            log.error("BATCH JOB FAILED: {}", jobName);
            log.error("Execution ID: {}", jobExecutionId);
            log.error("Error: {}", errorMessage);
            log.error("====================================================");
        }

        // Add email notification logic here if needed
    }
}
