package com.bank.batch.common.control;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.NoSuchJobExecutionException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/batch/control")
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "batch.registry.enabled", havingValue = "true", matchIfMissing = true)
public class BatchControlEndpoint {

    private final JobOperator jobOperator;
    private final JobExplorer jobExplorer;
    private final BatchControlState controlState;

    @PostMapping("/stop/{executionId}")
    public ResponseEntity<ControlResponse> stopJob(@PathVariable Long executionId) {
        try {
            log.info("Received stop request for execution: {}", executionId);

            // Check if job execution exists
            JobExecution jobExecution = jobExplorer.getJobExecution(executionId);
            if (jobExecution == null) {
                return ResponseEntity.badRequest().body(
                        new ControlResponse(false, "Job execution not found: " + executionId, executionId));
            }

            // Check if job is running
            if (!jobExecution.getStatus().isRunning()) {
                return ResponseEntity.badRequest().body(
                        new ControlResponse(false, "Job is not running. Status: " + jobExecution.getStatus(), executionId));
            }

            // Stop the job
            boolean stopped = jobOperator.stop(executionId);

            if (stopped) {
                log.info("Successfully stopped job execution: {}", executionId);
                return ResponseEntity.ok(new ControlResponse(true, "Job stopped successfully", executionId));
            } else {
                log.warn("Failed to stop job execution: {}", executionId);
                return ResponseEntity.badRequest().body(
                        new ControlResponse(false, "Failed to stop job", executionId));
            }

        } catch (NoSuchJobExecutionException e) {
            log.error("Job execution not found: {}", executionId, e);
            return ResponseEntity.badRequest().body(
                    new ControlResponse(false, "Job execution not found: " + executionId, executionId));
        } catch (Exception e) {
            log.error("Error stopping job execution {}: {}", executionId, e.getMessage(), e);
            return ResponseEntity.internalServerError().body(
                    new ControlResponse(false, "Error: " + e.getMessage(), executionId));
        }
    }

    @PostMapping("/restart/{executionId}")
    public ResponseEntity<ControlResponse> restartJob(@PathVariable Long executionId) {
        try {
            log.info("Received restart request for execution: {}", executionId);

            // Check if job execution exists
            JobExecution jobExecution = jobExplorer.getJobExecution(executionId);
            if (jobExecution == null) {
                return ResponseEntity.badRequest().body(
                        new ControlResponse(false, "Job execution not found: " + executionId, executionId));
            }

            // Check if job is restartable
            BatchStatus status = jobExecution.getStatus();
            if (status != BatchStatus.FAILED && status != BatchStatus.STOPPED) {
                return ResponseEntity.badRequest().body(
                        new ControlResponse(false, "Job can only be restarted if FAILED or STOPPED. Current status: " + status, executionId));
            }

            // Restart the job
            Long newExecutionId = jobOperator.restart(executionId);

            log.info("Successfully restarted job execution: {} -> {}", executionId, newExecutionId);
            return ResponseEntity.ok(new ControlResponse(true, "Job restarted successfully", newExecutionId));

        } catch (NoSuchJobExecutionException e) {
            log.error("Job execution not found: {}", executionId, e);
            return ResponseEntity.badRequest().body(
                    new ControlResponse(false, "Job execution not found: " + executionId, executionId));
        } catch (Exception e) {
            log.error("Error restarting job execution {}: {}", executionId, e.getMessage(), e);
            return ResponseEntity.internalServerError().body(
                    new ControlResponse(false, "Error: " + e.getMessage(), executionId));
        }
    }

    @PostMapping("/abandon/{executionId}")
    public ResponseEntity<ControlResponse> abandonJob(@PathVariable Long executionId) {
        try {
            log.info("Received abandon request for execution: {}", executionId);

            // Check if job execution exists
            JobExecution jobExecution = jobExplorer.getJobExecution(executionId);
            if (jobExecution == null) {
                return ResponseEntity.badRequest().body(
                        new ControlResponse(false, "Job execution not found: " + executionId, executionId));
            }

            // Abandon the job
            jobOperator.abandon(executionId);

            log.info("Successfully abandoned job execution: {}", executionId);
            return ResponseEntity.ok(new ControlResponse(true, "Job abandoned successfully", executionId));

        } catch (NoSuchJobExecutionException e) {
            log.error("Job execution not found: {}", executionId, e);
            return ResponseEntity.badRequest().body(
                    new ControlResponse(false, "Job execution not found: " + executionId, executionId));
        } catch (Exception e) {
            log.error("Error abandoning job execution {}: {}", executionId, e.getMessage(), e);
            return ResponseEntity.internalServerError().body(
                    new ControlResponse(false, "Error: " + e.getMessage(), executionId));
        }
    }

    @PostMapping("/pause")
    public ResponseEntity<ControlResponse> pause() {
        log.info("Received pause request for batch instance");
        try {
            controlState.pause();
            log.info("Batch instance paused successfully");
            ControlResponse response = new ControlResponse(true, "Instance paused successfully", null);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error pausing instance: {}", e.getMessage(), e);
            ControlResponse errorResponse = new ControlResponse(false, "Error: " + e.getMessage(), null);
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    @PostMapping("/resume")
    public ResponseEntity<ControlResponse> resume() {
        log.info("Received resume request for batch instance");
        try {
            controlState.resume();
            log.info("Batch instance resumed successfully");
            ControlResponse response = new ControlResponse(true, "Instance resumed successfully", null);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error resuming instance: {}", e.getMessage(), e);
            ControlResponse errorResponse = new ControlResponse(false, "Error: " + e.getMessage(), null);
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    public record ControlResponse(boolean success, String message, Long executionId) {
    }
}
