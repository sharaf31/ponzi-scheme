package com.bank.batch.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "batch.registry")
public class BatchRegistryProperties {

    /**
     * Enable/disable batch registration with admin
     */
    private boolean enabled = true;

    /**
     * URL of the batch admin server
     */
    private String adminUrl = "http://localhost:8080";

    /**
     * Heartbeat interval
     */
    private Duration heartbeatInterval = Duration.ofSeconds(30);

    /**
     * Connection timeout for admin server
     */
    private Duration connectTimeout = Duration.ofSeconds(5);

    /**
     * Read timeout for admin server
     */
    private Duration readTimeout = Duration.ofSeconds(10);

    /**
     * Maximum retry attempts for registration
     */
    private int maxRetryAttempts = 3;

    /**
     * Retry delay between attempts
     */
    private Duration retryDelay = Duration.ofSeconds(5);
}
