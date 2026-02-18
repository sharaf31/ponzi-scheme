package com.bank.batch.admin.service;

import com.bank.batch.admin.dto.ControlResponse;
import com.bank.batch.admin.model.BatchCommand;
import com.bank.batch.admin.model.BatchInstance;
import com.bank.batch.admin.model.JobExecutionLog;
import com.bank.batch.admin.model.RegisteredBatch;
import com.bank.batch.admin.repository.BatchCommandRepository;
import com.bank.batch.admin.repository.BatchInstanceRepository;
import com.bank.batch.admin.repository.JobExecutionLogRepository;
import com.bank.batch.admin.repository.RegisteredBatchRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
public class BatchControlService {

    private final BatchCommandRepository commandRepository;
    private final BatchInstanceRepository instanceRepository;
    private final JobExecutionLogRepository executionLogRepository;
    private final RegisteredBatchRepository batchRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final RestTemplate restTemplate;

    public BatchControlService(
            BatchCommandRepository commandRepository,
            BatchInstanceRepository instanceRepository,
            JobExecutionLogRepository executionLogRepository,
            RegisteredBatchRepository batchRepository,
            SimpMessagingTemplate messagingTemplate,
            RestTemplateBuilder restTemplateBuilder) {
        this.commandRepository = commandRepository;
        this.instanceRepository = instanceRepository;
        this.executionLogRepository = executionLogRepository;
        this.batchRepository = batchRepository;
        this.messagingTemplate = messagingTemplate;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(10))
                .setReadTimeout(Duration.ofSeconds(30))
                .build();
    }

    @Transactional
    public CommandResult stopJob(String batchId, Long executionId) {
        log.info("Stopping job execution {} for batch {}", executionId, batchId);

        // Find the job execution
        Optional<JobExecutionLog> executionOpt = executionLogRepository.findByExecutionId(executionId);
        if (executionOpt.isEmpty()) {
            return CommandResult.failure("Job execution not found: " + executionId);
        }

        JobExecutionLog execution = executionOpt.get();
        if (execution.getStatus() != JobExecutionLog.JobStatus.STARTED) {
            return CommandResult.failure("Job is not running. Current status: " + execution.getStatus());
        }

        // Find the instance
        Optional<BatchInstance> instanceOpt = instanceRepository.findById(execution.getInstanceId());
        if (instanceOpt.isEmpty()) {
            return CommandResult.failure("Instance not found: " + execution.getInstanceId());
        }

        BatchInstance instance = instanceOpt.get();

        // Create command record
        BatchCommand command = BatchCommand.builder()
                .batchId(batchId)
                .instanceId(instance.getInstanceId())
                .executionId(executionId)
                .type(BatchCommand.CommandType.STOP)
                .status(BatchCommand.CommandStatus.PENDING)
                .createdAt(Instant.now())
                .build();
        command = commandRepository.save(command);

        // Send stop command to instance
        try {
            String url = instance.getBaseUrl() + "/api/batch/control/stop/" + executionId;
            log.info("Sending stop request to: {}", url);

            ResponseEntity<ControlResponse> response = restTemplate.postForEntity(url, null, ControlResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().isSuccess()) {
                command.setStatus(BatchCommand.CommandStatus.SUCCESS);
                command.setExecutedAt(Instant.now());
                command.setResult("Job stop initiated successfully");
            } else {
                command.setStatus(BatchCommand.CommandStatus.FAILED);
                command.setExecutedAt(Instant.now());
                command.setResult(response.getBody() != null ? response.getBody().getMessage() : "Unknown error");
            }
            commandRepository.save(command);

            // Update job execution status
            execution.setStatus(JobExecutionLog.JobStatus.STOPPED);
            execution.setEndTime(Instant.now());
            execution.setExitMessage("Stopped by admin");
            executionLogRepository.save(execution);

            // Broadcast update
            broadcastControlUpdate(batchId, "Job " + executionId + " stopped successfully");

            return CommandResult.success("Job stopped successfully", command.getId());

        } catch (Exception e) {
            log.error("Failed to stop job execution {}: {}", executionId, e.getMessage(), e);
            command.setStatus(BatchCommand.CommandStatus.FAILED);
            command.setExecutedAt(Instant.now());
            command.setResult("Error: " + e.getMessage());
            commandRepository.save(command);

            return CommandResult.failure("Failed to stop job: " + e.getMessage());
        }
    }

    @Transactional
    public CommandResult restartJob(String batchId, Long executionId) {
        log.info("Restarting job execution {} for batch {}", executionId, batchId);

        // Find the job execution
        Optional<JobExecutionLog> executionOpt = executionLogRepository.findByExecutionId(executionId);
        if (executionOpt.isEmpty()) {
            return CommandResult.failure("Job execution not found: " + executionId);
        }

        JobExecutionLog execution = executionOpt.get();
        if (execution.getStatus() != JobExecutionLog.JobStatus.FAILED &&
            execution.getStatus() != JobExecutionLog.JobStatus.STOPPED) {
            return CommandResult.failure("Job can only be restarted if FAILED or STOPPED. Current status: " + execution.getStatus());
        }

        // Find any running instance of this batch
        Optional<BatchInstance> instanceOpt = instanceRepository.findByBatch_BatchIdAndStatus(
                batchId, BatchInstance.InstanceStatus.RUNNING).stream().findFirst();

        if (instanceOpt.isEmpty()) {
            return CommandResult.failure("No running instance found for batch: " + batchId);
        }

        BatchInstance instance = instanceOpt.get();

        // Create command record
        BatchCommand command = BatchCommand.builder()
                .batchId(batchId)
                .instanceId(instance.getInstanceId())
                .executionId(executionId)
                .type(BatchCommand.CommandType.RESTART)
                .status(BatchCommand.CommandStatus.PENDING)
                .createdAt(Instant.now())
                .build();
        command = commandRepository.save(command);

        // Send restart command to instance
        try {
            String url = instance.getBaseUrl() + "/api/batch/control/restart/" + executionId;
            log.info("Sending restart request to: {}", url);

            ResponseEntity<ControlResponse> response = restTemplate.postForEntity(url, null, ControlResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().isSuccess()) {
                command.setStatus(BatchCommand.CommandStatus.SUCCESS);
                command.setExecutedAt(Instant.now());
                command.setResult("Job restart initiated successfully");
            } else {
                command.setStatus(BatchCommand.CommandStatus.FAILED);
                command.setExecutedAt(Instant.now());
                command.setResult(response.getBody() != null ? response.getBody().getMessage() : "Unknown error");
            }
            commandRepository.save(command);

            // Broadcast update
            broadcastControlUpdate(batchId, "Job " + executionId + " restarted successfully");

            return CommandResult.success("Job restart initiated successfully", command.getId());

        } catch (Exception e) {
            log.error("Failed to restart job execution {}: {}", executionId, e.getMessage(), e);
            command.setStatus(BatchCommand.CommandStatus.FAILED);
            command.setExecutedAt(Instant.now());
            command.setResult("Error: " + e.getMessage());
            commandRepository.save(command);

            return CommandResult.failure("Failed to restart job: " + e.getMessage());
        }
    }

    @Transactional
    public CommandResult abandonJob(String batchId, Long executionId) {
        log.info("Abandoning job execution {} for batch {}", executionId, batchId);

        // Find the job execution
        Optional<JobExecutionLog> executionOpt = executionLogRepository.findByExecutionId(executionId);
        if (executionOpt.isEmpty()) {
            return CommandResult.failure("Job execution not found: " + executionId);
        }

        JobExecutionLog execution = executionOpt.get();

        // Find the instance
        Optional<BatchInstance> instanceOpt = instanceRepository.findById(execution.getInstanceId());
        if (instanceOpt.isEmpty()) {
            return CommandResult.failure("Instance not found: " + execution.getInstanceId());
        }

        BatchInstance instance = instanceOpt.get();

        // Create command record
        BatchCommand command = BatchCommand.builder()
                .batchId(batchId)
                .instanceId(instance.getInstanceId())
                .executionId(executionId)
                .type(BatchCommand.CommandType.ABANDON)
                .status(BatchCommand.CommandStatus.PENDING)
                .createdAt(Instant.now())
                .build();
        command = commandRepository.save(command);

        // Send abandon command to instance
        try {
            String url = instance.getBaseUrl() + "/api/batch/control/abandon/" + executionId;
            log.info("Sending abandon request to: {}", url);

            ResponseEntity<ControlResponse> response = restTemplate.postForEntity(url, null, ControlResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().isSuccess()) {
                command.setStatus(BatchCommand.CommandStatus.SUCCESS);
                command.setExecutedAt(Instant.now());
                command.setResult("Job abandoned successfully");
            } else {
                command.setStatus(BatchCommand.CommandStatus.FAILED);
                command.setExecutedAt(Instant.now());
                command.setResult(response.getBody() != null ? response.getBody().getMessage() : "Unknown error");
            }
            commandRepository.save(command);

            // Update job execution status
            execution.setStatus(JobExecutionLog.JobStatus.ABANDONED);
            execution.setEndTime(Instant.now());
            execution.setExitMessage("Abandoned by admin");
            executionLogRepository.save(execution);

            // Broadcast update
            broadcastControlUpdate(batchId, "Job " + executionId + " abandoned");

            return CommandResult.success("Job abandoned successfully", command.getId());

        } catch (Exception e) {
            log.error("Failed to abandon job execution {}: {}", executionId, e.getMessage(), e);
            command.setStatus(BatchCommand.CommandStatus.FAILED);
            command.setExecutedAt(Instant.now());
            command.setResult("Error: " + e.getMessage());
            commandRepository.save(command);

            return CommandResult.failure("Failed to abandon job: " + e.getMessage());
        }
    }

    @Transactional
    public CommandResult pauseInstance(String batchId, String instanceId) {
        log.info("Pausing instance {} for batch {}", instanceId, batchId);

        // Find the instance
        Optional<BatchInstance> instanceOpt = instanceRepository.findById(instanceId);
        if (instanceOpt.isEmpty()) {
            return CommandResult.failure("Instance not found: " + instanceId);
        }

        BatchInstance instance = instanceOpt.get();

        // Create command record
        BatchCommand command = BatchCommand.builder()
                .batchId(batchId)
                .instanceId(instanceId)
                .type(BatchCommand.CommandType.PAUSE)
                .status(BatchCommand.CommandStatus.PENDING)
                .createdAt(Instant.now())
                .build();
        command = commandRepository.save(command);

        // Send pause command to instance
        try {
            String url = instance.getBaseUrl() + "/api/batch/control/pause";
            log.info("Sending pause request to: {}", url);

            ResponseEntity<ControlResponse> response = restTemplate.postForEntity(url, null, ControlResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().isSuccess()) {
                command.setStatus(BatchCommand.CommandStatus.SUCCESS);
                command.setExecutedAt(Instant.now());
                command.setResult("Instance paused successfully");
            } else {
                command.setStatus(BatchCommand.CommandStatus.FAILED);
                command.setExecutedAt(Instant.now());
                command.setResult(response.getBody() != null ? response.getBody().getMessage() : "Unknown error");
            }
            commandRepository.save(command);

            // Broadcast update
            broadcastControlUpdate(batchId, "Instance " + instanceId + " paused");

            return CommandResult.success("Instance paused successfully", command.getId());

        } catch (Exception e) {
            log.error("Failed to pause instance {}: {}", instanceId, e.getMessage(), e);
            command.setStatus(BatchCommand.CommandStatus.FAILED);
            command.setExecutedAt(Instant.now());
            command.setResult("Error: " + e.getMessage());
            commandRepository.save(command);

            return CommandResult.failure("Failed to pause instance: " + e.getMessage());
        }
    }

    @Transactional
    public CommandResult resumeInstance(String batchId, String instanceId) {
        log.info("Resuming instance {} for batch {}", instanceId, batchId);

        // Find the instance
        Optional<BatchInstance> instanceOpt = instanceRepository.findById(instanceId);
        if (instanceOpt.isEmpty()) {
            return CommandResult.failure("Instance not found: " + instanceId);
        }

        BatchInstance instance = instanceOpt.get();

        // Create command record
        BatchCommand command = BatchCommand.builder()
                .batchId(batchId)
                .instanceId(instanceId)
                .type(BatchCommand.CommandType.RESUME)
                .status(BatchCommand.CommandStatus.PENDING)
                .createdAt(Instant.now())
                .build();
        command = commandRepository.save(command);

        // Send resume command to instance
        try {
            String url = instance.getBaseUrl() + "/api/batch/control/resume";
            log.info("Sending resume request to: {}", url);

            ResponseEntity<ControlResponse> response = restTemplate.postForEntity(url, null, ControlResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().isSuccess()) {
                command.setStatus(BatchCommand.CommandStatus.SUCCESS);
                command.setExecutedAt(Instant.now());
                command.setResult("Instance resumed successfully");
            } else {
                command.setStatus(BatchCommand.CommandStatus.FAILED);
                command.setExecutedAt(Instant.now());
                command.setResult(response.getBody() != null ? response.getBody().getMessage() : "Unknown error");
            }
            commandRepository.save(command);

            // Broadcast update
            broadcastControlUpdate(batchId, "Instance " + instanceId + " resumed");

            return CommandResult.success("Instance resumed successfully", command.getId());

        } catch (Exception e) {
            log.error("Failed to resume instance {}: {}", instanceId, e.getMessage(), e);
            command.setStatus(BatchCommand.CommandStatus.FAILED);
            command.setExecutedAt(Instant.now());
            command.setResult("Error: " + e.getMessage());
            commandRepository.save(command);

            return CommandResult.failure("Failed to resume instance: " + e.getMessage());
        }
    }

    private void broadcastControlUpdate(String batchId, String message) {
        Map<String, String> update = new HashMap<>();
        update.put("batchId", batchId);
        update.put("message", message);
        update.put("timestamp", Instant.now().toString());
        messagingTemplate.convertAndSend("/topic/batches/" + batchId + "/control", update);
        messagingTemplate.convertAndSend("/topic/commands/recent", update);
    }

    public record CommandResult(boolean success, String message, Long commandId) {
        public static CommandResult success(String message, Long commandId) {
            return new CommandResult(true, message, commandId);
        }

        public static CommandResult failure(String message) {
            return new CommandResult(false, message, null);
        }
    }
}
