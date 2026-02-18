package com.bank.batch.agreement.service;

import com.bank.batch.agreement.entity.BatchJobRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Slf4j
@Service
public class EmailNotificationService {

    // TODO: Inject MailSender when email is configured
    // private final JavaMailSender mailSender;

    public void sendJobStartNotification(BatchJobRegistry jobConfig, String jobName, Long jobExecutionId) {
        if (!isEmailEnabled(jobConfig)) {
            return;
        }

        List<String> recipients = getRecipients(jobConfig);
        if (recipients.isEmpty()) {
            log.warn("No email recipients configured for job: {}", jobName);
            return;
        }

        String subject = String.format("Batch Job Started: %s", jobName);
        String body = String.format(
                "Batch job has been started.\n\n" +
                "Job Name: %s\n" +
                "Execution ID: %s\n" +
                "Started At: %s\n",
                jobName, jobExecutionId, java.time.LocalDateTime.now()
        );

        sendEmail(recipients, subject, body);
    }

    public void sendJobCompletionNotification(BatchJobRegistry jobConfig, String jobName,
                                               Long jobExecutionId, String status,
                                               long recordsProcessed, long recordsFailed) {
        if (!isEmailEnabled(jobConfig)) {
            return;
        }

        List<String> recipients = getRecipients(jobConfig);
        if (recipients.isEmpty()) {
            log.warn("No email recipients configured for job: {}", jobName);
            return;
        }

        String subject = String.format("Batch Job Completed: %s - %s", jobName, status);
        String body = String.format(
                "Batch job has completed.\n\n" +
                "Job Name: %s\n" +
                "Execution ID: %s\n" +
                "Status: %s\n" +
                "Records Processed: %d\n" +
                "Records Failed: %d\n" +
                "Completed At: %s\n",
                jobName, jobExecutionId, status, recordsProcessed, recordsFailed,
                java.time.LocalDateTime.now()
        );

        sendEmail(recipients, subject, body);
    }

    public void sendJobFailureNotification(BatchJobRegistry jobConfig, String jobName,
                                            Long jobExecutionId, String errorMessage) {
        if (!isEmailEnabled(jobConfig)) {
            return;
        }

        List<String> recipients = getRecipients(jobConfig);
        if (recipients.isEmpty()) {
            log.warn("No email recipients configured for job: {}", jobName);
            return;
        }

        String subject = String.format("Batch Job Failed: %s", jobName);
        String body = String.format(
                "Batch job has failed.\n\n" +
                "Job Name: %s\n" +
                "Execution ID: %s\n" +
                "Error: %s\n" +
                "Failed At: %s\n",
                jobName, jobExecutionId, errorMessage, java.time.LocalDateTime.now()
        );

        sendEmail(recipients, subject, body);
    }

    public void sendJobStoppedNotification(BatchJobRegistry jobConfig, String jobName,
                                            Long jobExecutionId, String reason) {
        if (!isEmailEnabled(jobConfig)) {
            return;
        }

        List<String> recipients = getRecipients(jobConfig);
        if (recipients.isEmpty()) {
            log.warn("No email recipients configured for job: {}", jobName);
            return;
        }

        String subject = String.format("Batch Job Stopped: %s", jobName);
        String body = String.format(
                "Batch job has been stopped.\n\n" +
                "Job Name: %s\n" +
                "Execution ID: %s\n" +
                "Reason: %s\n" +
                "Stopped At: %s\n",
                jobName, jobExecutionId, reason, java.time.LocalDateTime.now()
        );

        sendEmail(recipients, subject, body);
    }

    private boolean isEmailEnabled(BatchJobRegistry jobConfig) {
        return jobConfig != null
                && jobConfig.getNotificationEnabled() != null
                && jobConfig.getNotificationEnabled()
                && jobConfig.getEmailEnabled() != null
                && jobConfig.getEmailEnabled();
    }

    private List<String> getRecipients(BatchJobRegistry jobConfig) {
        if (jobConfig == null || jobConfig.getEmailRecipients() == null
                || jobConfig.getEmailRecipients().trim().isEmpty()) {
            return List.of();
        }

        return Arrays.stream(jobConfig.getEmailRecipients().split(","))
                .map(String::trim)
                .filter(email -> !email.isEmpty())
                .toList();
    }

    private void sendEmail(List<String> recipients, String subject, String body) {
        // TODO: Implement actual email sending when JavaMailSender is configured
        // For now, just log the email that would be sent
        log.info("=== EMAIL NOTIFICATION ===");
        log.info("To: {}", String.join(", ", recipients));
        log.info("Subject: {}", subject);
        log.info("Body:\n{}", body);
        log.info("=========================");

        /*
         * Actual implementation with JavaMailSender:
         *
         * try {
         *     SimpleMailMessage message = new SimpleMailMessage();
         *     message.setTo(recipients.toArray(new String[0]));
         *     message.setSubject(subject);
         *     message.setText(body);
         *     mailSender.send(message);
         *     log.info("Email sent successfully to: {}", recipients);
         * } catch (Exception e) {
         *     log.error("Failed to send email: {}", e.getMessage(), e);
         * }
         */
    }
}
