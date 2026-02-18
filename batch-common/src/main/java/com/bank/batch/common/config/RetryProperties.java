package com.bank.batch.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Data
@ConfigurationProperties(prefix = "batch.retry")
public class RetryProperties {

    /**
     * Maximum retry attempts
     */
    private int maxRetries = 3;

    /**
     * Initial backoff interval
     */
    private Duration initialInterval = Duration.ofSeconds(1);

    /**
     * Backoff multiplier
     */
    private double multiplier = 2.0;

    /**
     * Maximum backoff interval
     */
    private Duration maxInterval = Duration.ofSeconds(30);

    /**
     * Skip limit for recoverable errors
     */
    private int skipLimit = 100;
}
