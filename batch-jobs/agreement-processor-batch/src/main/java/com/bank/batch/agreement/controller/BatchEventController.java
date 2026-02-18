package com.bank.batch.agreement.controller;

import com.bank.batch.agreement.entity.BatchEvent;
import com.bank.batch.agreement.repository.BatchEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/batch/events")
public class BatchEventController {

    private final BatchEventRepository batchEventRepository;

    public BatchEventController(BatchEventRepository batchEventRepository) {
        this.batchEventRepository = batchEventRepository;
    }

    @GetMapping
    public ResponseEntity<List<BatchEvent>> getAllEvents() {
        try {
            List<BatchEvent> events = batchEventRepository.findAll();
            return ResponseEntity.ok(events);
        } catch (Exception e) {
            log.error("Error retrieving all batch events: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/job/{jobName}")
    public ResponseEntity<List<BatchEvent>> getEventsByJobName(@PathVariable String jobName) {
        try {
            List<BatchEvent> events = batchEventRepository.findByJobName(jobName);
            return ResponseEntity.ok(events);
        } catch (Exception e) {
            log.error("Error retrieving events for job {}: {}", jobName, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/execution/{executionId}")
    public ResponseEntity<List<BatchEvent>> getEventsByExecutionId(@PathVariable Long executionId) {
        try {
            List<BatchEvent> events = batchEventRepository.findByJobExecutionId(executionId);
            return ResponseEntity.ok(events);
        } catch (Exception e) {
            log.error("Error retrieving events for execution {}: {}", executionId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/type/{eventType}")
    public ResponseEntity<List<BatchEvent>> getEventsByType(@PathVariable String eventType) {
        try {
            List<BatchEvent> events = batchEventRepository.findByEventType(eventType.toUpperCase());
            return ResponseEntity.ok(events);
        } catch (Exception e) {
            log.error("Error retrieving events of type {}: {}", eventType, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/recent")
    public ResponseEntity<List<BatchEvent>> getRecentEvents(
            @RequestParam(defaultValue = "24") int hours) {
        try {
            LocalDateTime since = LocalDateTime.now().minusHours(hours);
            List<BatchEvent> events = batchEventRepository.findByCreatedAtAfter(since);
            return ResponseEntity.ok(events);
        } catch (Exception e) {
            log.error("Error retrieving recent events: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
