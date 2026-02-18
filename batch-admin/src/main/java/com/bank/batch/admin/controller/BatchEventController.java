package com.bank.batch.admin.controller;

import com.bank.batch.admin.service.JobExecutionService;
import com.bank.batch.common.model.JobCompletionEvent;
import com.bank.batch.common.model.JobStartEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@Slf4j
public class BatchEventController {

    private final JobExecutionService jobExecutionService;
    private final SimpMessagingTemplate websocket;

    @PostMapping("/job-start")
    public ResponseEntity<Void> onJobStart(@RequestBody JobStartEvent event) {
        log.info("Job started: {} (batch: {}, execution: {})",
            event.getJobName(), event.getBatchId(), event.getExecutionId());

        jobExecutionService.recordJobStart(event);

        // Real-time dashboard update
        websocket.convertAndSend("/topic/jobs/started", event);

        return ResponseEntity.ok().build();
    }

    @PostMapping("/job-completion")
    public ResponseEntity<Void> onJobCompletion(@RequestBody JobCompletionEvent event) {
        log.info("Job completed: {} (batch: {}, status: {}, elapsed: {}ms)",
            event.getJobName(), event.getBatchId(), event.getStatus(), event.getElapsedTimeMs());

        jobExecutionService.recordJobCompletion(event);

        // Real-time dashboard update
        websocket.convertAndSend("/topic/jobs/completed", event);

        return ResponseEntity.ok().build();
    }
}
