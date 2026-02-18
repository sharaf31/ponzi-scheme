package com.bank.batch.admin.controller;

import com.bank.batch.admin.model.BatchCommand;
import com.bank.batch.admin.repository.BatchCommandRepository;
import com.bank.batch.admin.service.BatchControlService;
import com.bank.batch.admin.service.BatchControlService.CommandResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/batches")
@RequiredArgsConstructor
@Slf4j
public class BatchControlController {

    private final BatchControlService controlService;
    private final BatchCommandRepository commandRepository;

    @PostMapping("/{batchId}/jobs/{executionId}/stop")
    public ResponseEntity<CommandResult> stopJob(
            @PathVariable String batchId,
            @PathVariable Long executionId) {
        log.info("Received stop request for job {} in batch {}", executionId, batchId);
        CommandResult result = controlService.stopJob(batchId, executionId);
        return result.success() ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    @PostMapping("/{batchId}/jobs/{executionId}/restart")
    public ResponseEntity<CommandResult> restartJob(
            @PathVariable String batchId,
            @PathVariable Long executionId) {
        log.info("Received restart request for job {} in batch {}", executionId, batchId);
        CommandResult result = controlService.restartJob(batchId, executionId);
        return result.success() ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    @PostMapping("/{batchId}/jobs/{executionId}/abandon")
    public ResponseEntity<CommandResult> abandonJob(
            @PathVariable String batchId,
            @PathVariable Long executionId) {
        log.info("Received abandon request for job {} in batch {}", executionId, batchId);
        CommandResult result = controlService.abandonJob(batchId, executionId);
        return result.success() ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    @PostMapping("/{batchId}/instances/{instanceId}/pause")
    public ResponseEntity<CommandResult> pauseInstance(
            @PathVariable String batchId,
            @PathVariable String instanceId) {
        log.info("Received pause request for instance {} in batch {}", instanceId, batchId);
        CommandResult result = controlService.pauseInstance(batchId, instanceId);
        return result.success() ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    @PostMapping("/{batchId}/instances/{instanceId}/resume")
    public ResponseEntity<CommandResult> resumeInstance(
            @PathVariable String batchId,
            @PathVariable String instanceId) {
        log.info("Received resume request for instance {} in batch {}", instanceId, batchId);
        CommandResult result = controlService.resumeInstance(batchId, instanceId);
        return result.success() ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    @GetMapping("/{batchId}/commands")
    public ResponseEntity<Page<BatchCommand>> getCommandHistory(
            @PathVariable String batchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Fetching command history for batch {}", batchId);
        Page<BatchCommand> commands = commandRepository.findByBatchIdOrderByCreatedAtDesc(
                batchId, PageRequest.of(page, size));
        return ResponseEntity.ok(commands);
    }

    @GetMapping("/commands/recent")
    public ResponseEntity<Page<BatchCommand>> getRecentCommands(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        log.info("Fetching recent commands");
        Page<BatchCommand> commands = commandRepository.findRecentCommands(PageRequest.of(page, size));
        return ResponseEntity.ok(commands);
    }
}
