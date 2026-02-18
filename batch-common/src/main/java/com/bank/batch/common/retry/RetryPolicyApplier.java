package com.bank.batch.common.retry;

import com.bank.batch.common.config.RetryProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.step.builder.FaultTolerantStepBuilder;
import org.springframework.batch.core.step.builder.SimpleStepBuilder;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

/**
 * Utility class for applying standardized retry policies to batch steps.
 */
@RequiredArgsConstructor
public class RetryPolicyApplier {

    private final RetryProperties properties;

    /**
     * Apply retry and skip policies to a step builder.
     *
     * @param stepBuilder the step builder to configure
     * @param <I> input type
     * @param <O> output type
     * @return configured fault-tolerant step builder
     */
    public <I, O> FaultTolerantStepBuilder<I, O> applyRetryPolicy(
            SimpleStepBuilder<I, O> stepBuilder) {

        return stepBuilder
            .faultTolerant()
            // Retry configuration
            .retryLimit(properties.getMaxRetries())
            .retry(TransientDataAccessException.class)
            .retry(ConnectException.class)
            .retry(SocketTimeoutException.class)
            .backOffPolicy(createBackOffPolicy())
            // Skip configuration
            .skipLimit(properties.getSkipLimit());
    }

    /**
     * Apply retry policy with custom retryable exceptions.
     *
     * @param stepBuilder the step builder to configure
     * @param retryableExceptions exceptions that should trigger retry
     * @param <I> input type
     * @param <O> output type
     * @return configured fault-tolerant step builder
     */
    @SafeVarargs
    public final <I, O> FaultTolerantStepBuilder<I, O> applyRetryPolicy(
            SimpleStepBuilder<I, O> stepBuilder,
            Class<? extends Throwable>... retryableExceptions) {

        FaultTolerantStepBuilder<I, O> faultTolerantBuilder = stepBuilder
            .faultTolerant()
            .retryLimit(properties.getMaxRetries())
            .backOffPolicy(createBackOffPolicy())
            .skipLimit(properties.getSkipLimit());

        for (Class<? extends Throwable> exceptionClass : retryableExceptions) {
            faultTolerantBuilder.retry(exceptionClass);
        }

        return faultTolerantBuilder;
    }

    private ExponentialBackOffPolicy createBackOffPolicy() {
        ExponentialBackOffPolicy policy = new ExponentialBackOffPolicy();
        policy.setInitialInterval(properties.getInitialInterval().toMillis());
        policy.setMultiplier(properties.getMultiplier());
        policy.setMaxInterval(properties.getMaxInterval().toMillis());
        return policy;
    }
}
