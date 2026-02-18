package com.bank.batch.agreement.controller;

import com.bank.batch.agreement.dto.BatchConfigurationRequest;
import com.bank.batch.agreement.dto.EmailConfigurationRequest;
import com.bank.batch.agreement.entity.BatchJobRegistry;
import com.bank.batch.agreement.service.BatchRegistryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/batch/config")
public class BatchConfigurationController {

    private final BatchRegistryService batchRegistryService;

    public BatchConfigurationController(BatchRegistryService batchRegistryService) {
        this.batchRegistryService = batchRegistryService;
    }

    @GetMapping("/{jobName}")
    public ResponseEntity<BatchJobRegistry> getJobConfiguration(@PathVariable String jobName) {
        try {
            BatchJobRegistry jobConfig = batchRegistryService.getJobConfig(jobName);
            if (jobConfig == null) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok(jobConfig);
        } catch (Exception e) {
            log.error("Error retrieving job configuration for {}: {}", jobName, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PutMapping("/{jobName}/workers")
    public ResponseEntity<Map<String, Object>> updateWorkerConfiguration(
            @PathVariable String jobName,
            @RequestBody BatchConfigurationRequest request) {
        try {
            // Check if job is currently running
            if (batchRegistryService.isJobRunning(jobName)) {
                Map<String, Object> error = new HashMap<>();
                error.put("error", "Cannot update configuration while job is running");
                error.put("jobName", jobName);
                error.put("isRunning", true);
                return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
            }

            // Update configuration
            batchRegistryService.updateJobConfiguration(
                    jobName,
                    request.getConcurrentThreads(),
                    request.getChunkSize(),
                    request.getThreadPoolSize()
            );

            // Get updated configuration
            BatchJobRegistry updatedConfig = batchRegistryService.getJobConfig(jobName);

            Map<String, Object> response = new HashMap<>();
            response.put("message", "Configuration updated successfully");
            response.put("jobName", jobName);
            response.put("configuration", updatedConfig);

            return ResponseEntity.ok(response);

        } catch (IllegalStateException e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            error.put("jobName", jobName);
            return ResponseEntity.status(HttpStatus.CONFLICT).body(error);

        } catch (Exception e) {
            log.error("Error updating worker configuration for {}: {}", jobName, e.getMessage(), e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Failed to update configuration: " + e.getMessage());
            error.put("jobName", jobName);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    @PutMapping("/{jobName}/email")
    public ResponseEntity<Map<String, Object>> updateEmailConfiguration(
            @PathVariable String jobName,
            @RequestBody EmailConfigurationRequest request) {
        try {
            // Update email configuration
            batchRegistryService.updateEmailConfiguration(
                    jobName,
                    request.getEmailEnabled(),
                    request.getEmailRecipients()
            );

            // Get updated configuration
            BatchJobRegistry updatedConfig = batchRegistryService.getJobConfig(jobName);

            Map<String, Object> response = new HashMap<>();
            response.put("message", "Email configuration updated successfully");
            response.put("jobName", jobName);
            response.put("emailEnabled", updatedConfig.getEmailEnabled());
            response.put("emailRecipients", updatedConfig.getEmailRecipients());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error updating email configuration for {}: {}", jobName, e.getMessage(), e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Failed to update email configuration: " + e.getMessage());
            error.put("jobName", jobName);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    @GetMapping("/{jobName}/status")
    public ResponseEntity<Map<String, Object>> getJobStatus(@PathVariable String jobName) {
        try {
            BatchJobRegistry jobConfig = batchRegistryService.getJobConfig(jobName);
            if (jobConfig == null) {
                return ResponseEntity.notFound().build();
            }

            Map<String, Object> status = new HashMap<>();
            status.put("jobName", jobName);
            status.put("enabled", jobConfig.getEnabled());
            status.put("isRunning", jobConfig.getIsRunning());
            status.put("concurrentThreads", jobConfig.getConcurrentThreads());
            status.put("chunkSize", jobConfig.getChunkSize());
            status.put("threadPoolSize", jobConfig.getThreadPoolSize());

            return ResponseEntity.ok(status);

        } catch (Exception e) {
            log.error("Error retrieving job status for {}: {}", jobName, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
