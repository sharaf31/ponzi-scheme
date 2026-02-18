package com.bank.batch.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "batch.notification")
public class NotificationProperties {

    /**
     * Enable/disable notifications
     */
    private boolean enabled = true;

    /**
     * Email recipients for notifications
     */
    private List<String> recipients = new ArrayList<>();

    /**
     * Dashboard URL for links in notifications
     */
    private String dashboardUrl = "http://localhost:8080";

    /**
     * Notify on job success
     */
    private boolean notifyOnSuccess = false;

    /**
     * Notify on job failure
     */
    private boolean notifyOnFailure = true;

    /**
     * Notify on job warning (e.g., high skip count)
     */
    private boolean notifyOnWarning = true;

    /**
     * Threshold for skip count warning (percentage)
     */
    private int skipWarningThreshold = 5;
}
