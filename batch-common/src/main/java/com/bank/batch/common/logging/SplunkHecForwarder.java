package com.bank.batch.common.logging;

import com.bank.batch.common.config.SplunkProperties;
import com.bank.batch.common.model.BatchEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.net.InetAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Splunk forwarder that uses HTTP Event Collector (HEC).
 * For environments with internal network access to Splunk.
 * Batches events for efficient transmission.
 */
@Slf4j
public class SplunkHecForwarder implements SplunkForwarder {

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private final String hecUrl;
    private final String hecToken;
    private final String sourcetype;
    private final String source;
    private final String index;
    private final String hostname;
    private final int batchSize;
    private final long flushIntervalMs;

    private final BlockingQueue<BatchEvent> eventQueue;
    private final ExecutorService executor;
    private volatile boolean running = true;

    public SplunkHecForwarder(SplunkProperties properties) {
        this.objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.restTemplate = new RestTemplate();
        this.hecUrl = properties.getHecUrl();
        this.hecToken = properties.getHecToken();
        this.sourcetype = properties.getSourcetype();
        this.source = properties.getSource();
        this.index = properties.getIndex();
        this.hostname = getHostName();
        this.batchSize = properties.getBatchSize();
        this.flushIntervalMs = properties.getFlushIntervalMs();

        this.eventQueue = new LinkedBlockingQueue<>(10000);
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "splunk-hec-forwarder");
            t.setDaemon(true);
            return t;
        });
    }

    @PostConstruct
    public void startForwarding() {
        executor.submit(this::processQueue);
        log.info("Splunk HEC forwarder started");
    }

    @PreDestroy
    public void shutdown() {
        running = false;
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("Splunk HEC forwarder stopped");
    }

    @Override
    public void forward(BatchEvent event) {
        if (!eventQueue.offer(event)) {
            log.warn("Splunk event queue full, dropping event: {}", event.getEventType());
        }
    }

    private void processQueue() {
        List<BatchEvent> batch = new ArrayList<>();
        long lastFlush = System.currentTimeMillis();

        while (running) {
            try {
                BatchEvent event = eventQueue.poll(1, TimeUnit.SECONDS);

                if (event != null) {
                    batch.add(event);
                }

                boolean shouldFlush = batch.size() >= batchSize ||
                    (System.currentTimeMillis() - lastFlush >= flushIntervalMs && !batch.isEmpty());

                if (shouldFlush) {
                    sendToHec(batch);
                    batch.clear();
                    lastFlush = System.currentTimeMillis();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("Error processing Splunk event queue", e);
            }
        }

        // Flush remaining events on shutdown
        if (!batch.isEmpty()) {
            try {
                sendToHec(batch);
            } catch (Exception e) {
                log.error("Error flushing remaining Splunk events", e);
            }
        }
    }

    private void sendToHec(List<BatchEvent> events) {
        if (events.isEmpty() || hecUrl == null || hecToken == null) {
            return;
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Splunk " + hecToken);
            headers.setContentType(MediaType.APPLICATION_JSON);

            String payload = events.stream()
                .map(this::toSplunkFormat)
                .collect(Collectors.joining("\n"));

            HttpEntity<String> request = new HttpEntity<>(payload, headers);
            restTemplate.postForEntity(hecUrl, request, String.class);

            log.debug("Sent {} events to Splunk HEC", events.size());
        } catch (Exception e) {
            log.error("Failed to send events to Splunk HEC", e);
        }
    }

    private String toSplunkFormat(BatchEvent event) {
        try {
            Map<String, Object> splunkEvent = new HashMap<>();
            splunkEvent.put("time", Instant.now().toEpochMilli() / 1000.0);
            splunkEvent.put("source", source);
            splunkEvent.put("sourcetype", sourcetype);
            splunkEvent.put("host", hostname);
            if (index != null) {
                splunkEvent.put("index", index);
            }
            splunkEvent.put("event", event);

            return objectMapper.writeValueAsString(splunkEvent);
        } catch (Exception e) {
            log.error("Failed to serialize Splunk event", e);
            return "";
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
