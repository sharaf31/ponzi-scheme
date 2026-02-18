package com.bank.batch.common.notification;

import com.bank.batch.common.config.NotificationProperties;
import com.bank.batch.common.model.JobCompletionEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;

import jakarta.mail.internet.MimeMessage;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Slf4j
public class NotificationClient {

    private final NotificationProperties properties;
    private final JavaMailSender mailSender;
    private final DateTimeFormatter formatter = DateTimeFormatter
        .ofPattern("yyyy-MM-dd HH:mm:ss")
        .withZone(ZoneId.systemDefault());

    public NotificationClient(NotificationProperties properties, JavaMailSender mailSender) {
        this.properties = properties;
        this.mailSender = mailSender;
    }

    @Async
    public void sendFailureNotification(JobCompletionEvent event) {
        if (!properties.isEnabled() || !properties.isNotifyOnFailure()) {
            return;
        }

        if (mailSender == null) {
            log.debug("Mail sender not configured, skipping email notification");
            return;
        }

        if (properties.getRecipients().isEmpty()) {
            log.warn("No notification recipients configured");
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(properties.getRecipients().toArray(new String[0]));
            helper.setSubject(String.format("[BATCH ALERT] %s - %s FAILED",
                event.getBatchId(), event.getJobName()));
            helper.setText(buildFailureEmailBody(event), true);

            mailSender.send(message);
            log.info("Failure notification sent for job: {}", event.getJobName());
        } catch (Exception e) {
            log.error("Failed to send failure notification", e);
        }
    }

    @Async
    public void sendSuccessNotification(JobCompletionEvent event) {
        if (!properties.isEnabled() || !properties.isNotifyOnSuccess()) {
            return;
        }

        if (mailSender == null) {
            log.debug("Mail sender not configured, skipping email notification");
            return;
        }

        if (properties.getRecipients().isEmpty()) {
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(properties.getRecipients().toArray(new String[0]));
            helper.setSubject(String.format("[BATCH INFO] %s - %s Completed Successfully",
                event.getBatchId(), event.getJobName()));
            helper.setText(buildSuccessEmailBody(event), true);

            mailSender.send(message);
            log.info("Success notification sent for job: {}", event.getJobName());
        } catch (Exception e) {
            log.error("Failed to send success notification", e);
        }
    }

    @Async
    public void sendWarningNotification(JobCompletionEvent event, String warningMessage) {
        if (!properties.isEnabled() || !properties.isNotifyOnWarning()) {
            return;
        }

        if (mailSender == null) {
            log.debug("Mail sender not configured, skipping email notification");
            return;
        }

        if (properties.getRecipients().isEmpty()) {
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(properties.getRecipients().toArray(new String[0]));
            helper.setSubject(String.format("[BATCH WARNING] %s - %s",
                event.getBatchId(), event.getJobName()));
            helper.setText(buildWarningEmailBody(event, warningMessage), true);

            mailSender.send(message);
            log.info("Warning notification sent for job: {}", event.getJobName());
        } catch (Exception e) {
            log.error("Failed to send warning notification", e);
        }
    }

    private String buildFailureEmailBody(JobCompletionEvent event) {
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <style>
                    body { font-family: Arial, sans-serif; }
                    table { border-collapse: collapse; margin: 10px 0; }
                    th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }
                    th { background-color: #f2f2f2; }
                    .error { color: #d32f2f; }
                    .header { background-color: #d32f2f; color: white; padding: 10px; }
                    pre { background-color: #f5f5f5; padding: 10px; overflow-x: auto; }
                </style>
            </head>
            <body>
                <div class="header">
                    <h2>⚠️ Batch Job Failure Alert</h2>
                </div>
                
                <h3>Job Details</h3>
                <table>
                    <tr><th>Batch ID</th><td>%s</td></tr>
                    <tr><th>Instance ID</th><td>%s</td></tr>
                    <tr><th>Job Name</th><td>%s</td></tr>
                    <tr><th>Execution ID</th><td>%d</td></tr>
                    <tr><th>Status</th><td class="error"><strong>%s</strong></td></tr>
                    <tr><th>Exit Code</th><td>%s</td></tr>
                    <tr><th>Start Time</th><td>%s</td></tr>
                    <tr><th>End Time</th><td>%s</td></tr>
                    <tr><th>Elapsed Time</th><td>%s</td></tr>
                </table>
                
                <h3>Processing Summary</h3>
                <table>
                    <tr><th>Read Count</th><td>%d</td></tr>
                    <tr><th>Write Count</th><td>%d</td></tr>
                    <tr><th>Skip Count</th><td>%d</td></tr>
                    <tr><th>Rollback Count</th><td>%d</td></tr>
                </table>
                
                %s
                
                <p><a href="%s/batches/%s/executions/%d">View in Dashboard</a></p>
            </body>
            </html>
            """,
            event.getBatchId(),
            event.getInstanceId(),
            event.getJobName(),
            event.getExecutionId(),
            event.getStatus(),
            event.getExitCode(),
            formatInstant(event.getStartTime()),
            formatInstant(event.getEndTime()),
            formatDuration(event.getElapsedTimeMs()),
            event.getTotalReadCount(),
            event.getTotalWriteCount(),
            event.getTotalSkipCount(),
            event.getTotalRollbackCount(),
            event.getFailureException() != null ?
                "<h3>Error Details</h3><pre>" + escapeHtml(event.getFailureException()) + "</pre>" : "",
            properties.getDashboardUrl(),
            event.getBatchId(),
            event.getExecutionId()
        );
    }

    private String buildSuccessEmailBody(JobCompletionEvent event) {
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <style>
                    body { font-family: Arial, sans-serif; }
                    table { border-collapse: collapse; margin: 10px 0; }
                    th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }
                    th { background-color: #f2f2f2; }
                    .success { color: #2e7d32; }
                    .header { background-color: #2e7d32; color: white; padding: 10px; }
                </style>
            </head>
            <body>
                <div class="header">
                    <h2>✅ Batch Job Completed Successfully</h2>
                </div>
                
                <h3>Job Details</h3>
                <table>
                    <tr><th>Batch ID</th><td>%s</td></tr>
                    <tr><th>Job Name</th><td>%s</td></tr>
                    <tr><th>Execution ID</th><td>%d</td></tr>
                    <tr><th>Status</th><td class="success"><strong>%s</strong></td></tr>
                    <tr><th>Elapsed Time</th><td>%s</td></tr>
                </table>
                
                <h3>Processing Summary</h3>
                <table>
                    <tr><th>Read Count</th><td>%d</td></tr>
                    <tr><th>Write Count</th><td>%d</td></tr>
                    <tr><th>Skip Count</th><td>%d</td></tr>
                </table>
                
                <p><a href="%s/batches/%s/executions/%d">View in Dashboard</a></p>
            </body>
            </html>
            """,
            event.getBatchId(),
            event.getJobName(),
            event.getExecutionId(),
            event.getStatus(),
            formatDuration(event.getElapsedTimeMs()),
            event.getTotalReadCount(),
            event.getTotalWriteCount(),
            event.getTotalSkipCount(),
            properties.getDashboardUrl(),
            event.getBatchId(),
            event.getExecutionId()
        );
    }

    private String buildWarningEmailBody(JobCompletionEvent event, String warningMessage) {
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <style>
                    body { font-family: Arial, sans-serif; }
                    table { border-collapse: collapse; margin: 10px 0; }
                    th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }
                    th { background-color: #f2f2f2; }
                    .warning { color: #f57c00; }
                    .header { background-color: #f57c00; color: white; padding: 10px; }
                </style>
            </head>
            <body>
                <div class="header">
                    <h2>⚠️ Batch Job Warning</h2>
                </div>
                
                <p class="warning"><strong>Warning:</strong> %s</p>
                
                <h3>Job Details</h3>
                <table>
                    <tr><th>Batch ID</th><td>%s</td></tr>
                    <tr><th>Job Name</th><td>%s</td></tr>
                    <tr><th>Execution ID</th><td>%d</td></tr>
                    <tr><th>Status</th><td>%s</td></tr>
                </table>
                
                <p><a href="%s/batches/%s/executions/%d">View in Dashboard</a></p>
            </body>
            </html>
            """,
            warningMessage,
            event.getBatchId(),
            event.getJobName(),
            event.getExecutionId(),
            event.getStatus(),
            properties.getDashboardUrl(),
            event.getBatchId(),
            event.getExecutionId()
        );
    }

    private String formatInstant(Instant instant) {
        return instant != null ? formatter.format(instant) : "N/A";
    }

    private String formatDuration(Long millis) {
        if (millis == null) return "N/A";
        Duration duration = Duration.ofMillis(millis);
        long hours = duration.toHours();
        long minutes = duration.toMinutesPart();
        long seconds = duration.toSecondsPart();
        return String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
}
