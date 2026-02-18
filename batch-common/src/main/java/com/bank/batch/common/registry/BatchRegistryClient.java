package com.bank.batch.common.registry;

import com.bank.batch.common.config.BatchRegistryProperties;
import com.bank.batch.common.model.*;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.PreDestroy;
import java.net.InetAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
public class BatchRegistryClient {

    private final BatchRegistryProperties properties;
    private final RestTemplate restTemplate;
    private final ApplicationContext applicationContext;

    @Value("${spring.application.name:unknown-batch}")
    private String applicationName;

    @Value("${server.port:8080}")
    private int serverPort;

    @Getter
    private final String instanceId;

    public BatchRegistryClient(
            BatchRegistryProperties properties,
            RestTemplate restTemplate,
            ApplicationContext applicationContext) {
        this.properties = properties;
        this.restTemplate = restTemplate;
        this.applicationContext = applicationContext;
        this.instanceId = UUID.randomUUID().toString();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void registerOnStartup() {
        if (!properties.isEnabled()) {
            log.info("Batch registry is disabled, skipping registration");
            return;
        }

        BatchRegistration registration = BatchRegistration.builder()
            .batchId(applicationName)
            .instanceId(instanceId)
            .host(getHostName())
            .port(serverPort)
            .capabilities(discoverCapabilities())
            .jobs(discoverJobs())
            .status(BatchStatus.READY)
            .registeredAt(Instant.now())
            .build();

        int attempts = 0;
        while (attempts < properties.getMaxRetryAttempts()) {
            try {
                RegistrationResponse response = restTemplate.postForObject(
                    properties.getAdminUrl() + "/api/batches/register",
                    registration,
                    RegistrationResponse.class
                );

                if (response != null && response.isAccepted()) {
                    log.info("Successfully registered batch '{}' (instance: {}) with admin at {}",
                        applicationName, instanceId, properties.getAdminUrl());
                    return;
                }
            } catch (Exception e) {
                attempts++;
                log.warn("Failed to register with batch admin (attempt {}/{}): {}",
                    attempts, properties.getMaxRetryAttempts(), e.getMessage());

                if (attempts < properties.getMaxRetryAttempts()) {
                    try {
                        Thread.sleep(properties.getRetryDelay().toMillis());
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }

        log.error("Failed to register with batch admin after {} attempts. Batch will continue without monitoring.",
            properties.getMaxRetryAttempts());
    }

    @PreDestroy
    public void deregisterOnShutdown() {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            restTemplate.delete(
                properties.getAdminUrl() + "/api/batches/{batchId}/instances/{instanceId}",
                applicationName, instanceId
            );
            log.info("Successfully deregistered batch '{}' (instance: {}) from admin",
                applicationName, instanceId);
        } catch (Exception e) {
            log.warn("Failed to deregister from batch admin: {}", e.getMessage());
        }
    }

    public void sendHeartbeat(HeartbeatPayload payload) {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            restTemplate.postForEntity(
                properties.getAdminUrl() + "/api/batches/heartbeat",
                payload,
                Void.class
            );
        } catch (Exception e) {
            log.debug("Failed to send heartbeat: {}", e.getMessage());
        }
    }

    public void reportJobStart(JobStartEvent event) {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            restTemplate.postForEntity(
                properties.getAdminUrl() + "/api/events/job-start",
                event,
                Void.class
            );
        } catch (Exception e) {
            log.warn("Failed to report job start: {}", e.getMessage());
        }
    }

    public void reportJobCompletion(JobCompletionEvent event) {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            restTemplate.postForEntity(
                properties.getAdminUrl() + "/api/events/job-completion",
                event,
                Void.class
            );
        } catch (Exception e) {
            log.warn("Failed to report job completion: {}", e.getMessage());
        }
    }

    public String getBatchId() {
        return applicationName;
    }

    private List<String> discoverCapabilities() {
        List<String> capabilities = new ArrayList<>();

        if (isClassPresent("org.springframework.kafka.core.KafkaTemplate")) {
            capabilities.add("KAFKA");
        }
        if (isClassPresent("javax.sql.DataSource") || isClassPresent("jakarta.persistence.EntityManager")) {
            capabilities.add("DATABASE");
        }
        if (isClassPresent("org.springframework.web.client.RestTemplate")) {
            capabilities.add("REST_API");
        }
        if (isClassPresent("org.springframework.mail.javamail.JavaMailSender")) {
            capabilities.add("EMAIL");
        }

        return capabilities;
    }

    private List<JobInfo> discoverJobs() {
        return applicationContext.getBeansOfType(Job.class)
            .entrySet().stream()
            .map(entry -> JobInfo.builder()
                .name(entry.getValue().getName())
                .description("Job: " + entry.getKey())
                .build())
            .collect(Collectors.toList());
    }

    private boolean isClassPresent(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private String getHostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown";
        }
    }
}
