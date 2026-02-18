package com.bank.batch.admin.controller;

import com.bank.batch.admin.model.JobExecutionLog;
import com.bank.batch.admin.model.RegisteredBatch;
import com.bank.batch.admin.service.*;
import com.bank.batch.common.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/batches")
@RequiredArgsConstructor
@Slf4j
public class BatchRegistryController {

    private final BatchRegistryService registryService;
    private final JobExecutionService jobExecutionService;
    private final SimpMessagingTemplate websocket;

    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> registerBatch(
            @RequestBody @Valid BatchRegistration registration) {

        RegisteredBatch batch = registryService.register(registration);

        // Broadcast to dashboard
        websocket.convertAndSend("/topic/batches/registered",
            Map.of("batchId", batch.getBatchId(), "status", batch.getOverallStatus()));

        log.info("Batch registered: {} from {}:{}",
            registration.getBatchId(),
            registration.getHost(),
            registration.getPort());

        return ResponseEntity.ok(RegistrationResponse.builder()
            .accepted(true)
            .message("Successfully registered")
            .adminEndpoints(Map.of(
                "heartbeat", "/api/batches/heartbeat",
                "jobStart", "/api/events/job-start",
                "jobCompletion", "/api/events/job-completion"
            ))
            .build());
    }

    @DeleteMapping("/{batchId}/instances/{instanceId}")
    public ResponseEntity<Void> deregisterInstance(
            @PathVariable String batchId,
            @PathVariable String instanceId) {

        registryService.deregisterInstance(batchId, instanceId);
        websocket.convertAndSend("/topic/batches/deregistered",
            Map.of("batchId", batchId, "instanceId", instanceId));

        return ResponseEntity.ok().build();
    }

    @PostMapping("/heartbeat")
    public ResponseEntity<Void> receiveHeartbeat(
            @RequestBody HeartbeatPayload payload) {

        registryService.processHeartbeat(payload);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    public ResponseEntity<List<BatchSummary>> getAllBatches() {
        return ResponseEntity.ok(registryService.getAllBatchSummaries());
    }

    @GetMapping("/{batchId}")
    public ResponseEntity<BatchDetails> getBatchDetails(
            @PathVariable String batchId) {

        return registryService.getBatchDetails(batchId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{batchId}/executions")
    public ResponseEntity<Page<JobExecutionLog>> getExecutions(
            @PathVariable String batchId,
            @RequestParam(required = false) String jobName,
            @RequestParam(required = false) JobExecutionLog.JobStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return ResponseEntity.ok(
            jobExecutionService.getExecutions(
                batchId,
                jobName,
                status,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startTime"))
            )
        );
    }

    @GetMapping("/{batchId}/stats")
    public ResponseEntity<JobExecutionStats> getStats(@PathVariable String batchId) {
        return ResponseEntity.ok(jobExecutionService.getStats(batchId));
    }

    @GetMapping("/running-jobs")
    public ResponseEntity<List<JobExecutionLog>> getRunningJobs() {
        return ResponseEntity.ok(jobExecutionService.getRunningJobs());
    }
}
