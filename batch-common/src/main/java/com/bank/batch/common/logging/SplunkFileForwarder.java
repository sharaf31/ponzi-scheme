package com.bank.batch.common.logging;

import com.bank.batch.common.config.SplunkProperties;
import com.bank.batch.common.model.BatchEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Splunk forwarder that writes events to log files.
 * These files are picked up by Splunk Universal Forwarder.
 * Ideal for air-gapped environments without direct network access to Splunk.
 */
@Slf4j
public class SplunkFileForwarder implements SplunkForwarder {

    private final ObjectMapper objectMapper;
    private final Path logDirectory;
    private final String sourcetype;
    private final String source;
    private final String hostname;

    public SplunkFileForwarder(SplunkProperties properties) {
        this.objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.logDirectory = Path.of(properties.getLogDirectory());
        this.sourcetype = properties.getSourcetype();
        this.source = properties.getSource();
        this.hostname = getHostName();

        // Ensure log directory exists
        try {
            Files.createDirectories(logDirectory);
        } catch (IOException e) {
            log.error("Failed to create Splunk log directory: {}", logDirectory, e);
        }
    }

    @Override
    public void forward(BatchEvent event) {
        Map<String, Object> splunkEvent = new HashMap<>();
        splunkEvent.put("time", Instant.now().toEpochMilli() / 1000.0);
        splunkEvent.put("source", source);
        splunkEvent.put("sourcetype", sourcetype);
        splunkEvent.put("host", hostname);
        splunkEvent.put("event", event);

        try {
            String logLine = objectMapper.writeValueAsString(splunkEvent);
            Path logFile = logDirectory.resolve("batch-events-" + LocalDate.now() + ".log");

            synchronized (this) {
                Files.writeString(
                    logFile,
                    logLine + "\n",
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
                );
            }

            log.debug("Forwarded event to Splunk log file: {}", event.getEventType());
        } catch (IOException e) {
            log.error("Failed to write Splunk event to file", e);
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
