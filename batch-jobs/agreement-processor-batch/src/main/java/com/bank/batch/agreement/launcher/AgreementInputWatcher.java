package com.bank.batch.agreement.launcher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@RequiredArgsConstructor
@Slf4j
public class AgreementInputWatcher {

    private final JobLauncher jobLauncher;
    private final JobExplorer jobExplorer;

    @Qualifier("agreementProcessingJob")
    private final Job agreementProcessingJob;

    @Value("${batch.input.directory:./input}")
    private String inputDirectory;

    @Value("${batch.input.watcher.enabled:true}")
    private boolean watcherEnabled;

    // fixedDelayString only supports millisecond numbers
    @Value("${batch.input.watcher.scan-interval-ms:5000}")
    private long scanIntervalMs;

    @Value("${batch.input.watcher.running-stale-minutes:30}")
    private long runningStaleMinutes;

    private final Map<String, Long> launchedFileFingerprints = new HashMap<>();
    private final AtomicBoolean metadataWarningLogged = new AtomicBoolean(false);

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (!watcherEnabled) {
            log.info("Agreement input watcher is disabled.");
            return;
        }

        File dir = new File(inputDirectory);
        if (!dir.exists() && !dir.mkdirs()) {
            log.warn("Could not create input directory: {}", dir.getAbsolutePath());
        }
        log.info("Agreement input watcher started for directory: {} (scan={}ms)", normalizedDirectoryPath(dir), scanIntervalMs);
    }

    @Scheduled(fixedDelayString = "${batch.input.watcher.scan-interval-ms:5000}")
    public void scanAndLaunch() {
        if (!watcherEnabled) {
            return;
        }

        if (!isMetadataAvailable()) {
            return;
        }

        Set<JobExecution> runningExecutions = jobExplorer.findRunningJobExecutions("agreementProcessingJob");
        if (hasFreshRunningExecution(runningExecutions)) {
            log.debug("Watcher scan skipped launch: {} active execution(s) still running.", runningExecutions.size());
            return;
        }

        File inputDir = new File(inputDirectory);
        File[] files = inputDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".csv"));
        if (files == null || files.length == 0) {
            log.debug("Watcher scan completed: no CSV files found in {}", normalizedDirectoryPath(inputDir));
            return;
        }

        log.debug("Watcher scan found {} CSV file(s) in {}", files.length, normalizedDirectoryPath(inputDir));
        Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        for (File file : files) {
            if (!file.isFile()) {
                continue;
            }
            if (!shouldLaunch(file)) {
                log.debug("Watcher scan skipped unchanged file: {}", file.getAbsolutePath());
                continue;
            }
            launchForFile(file);
            return;
        }

        log.debug("Watcher scan completed: no new/changed CSV eligible for launch.");
    }

    private boolean isMetadataAvailable() {
        try {
            jobExplorer.getJobNames();
            if (metadataWarningLogged.getAndSet(false)) {
                log.info("Spring Batch metadata is accessible again. Agreement input watcher resumed.");
            }
            return true;
        } catch (Exception e) {
            if (isBatchMetadataSqlError(e)) {
                if (metadataWarningLogged.compareAndSet(false, true)) {
                    log.warn(
                            "Spring Batch metadata tables are not accessible. " +
                            "Agreement input watcher is paused until metadata is available: {}",
                            e.getMessage()
                    );
                } else {
                    log.debug("Agreement input watcher still paused due to metadata SQL error: {}", e.getMessage());
                }
                return false;
            }
            if (metadataWarningLogged.compareAndSet(false, true)) {
                log.warn(
                        "Agreement input watcher is paused due to database access issue. " +
                        "It will auto-resume when DB connectivity is healthy: {}",
                        e.getMessage()
                );
            } else {
                log.debug("Agreement input watcher still paused due to DB access issue: {}", e.getMessage());
            }
            return false;
        }
    }

    private boolean shouldLaunch(File file) {
        String key = file.getAbsolutePath();
        long fingerprint = fingerprint(file.toPath());
        Long lastFingerprint = launchedFileFingerprints.get(key);
        return lastFingerprint == null || lastFingerprint.longValue() != fingerprint;
    }

    private boolean hasFreshRunningExecution(Set<JobExecution> runningExecutions) {
        if (runningExecutions == null || runningExecutions.isEmpty()) {
            return false;
        }

        LocalDateTime staleCutoff = LocalDateTime.now().minusMinutes(runningStaleMinutes);
        List<Long> staleExecutionIds = new ArrayList<>();

        for (JobExecution execution : runningExecutions) {
            LocalDateTime marker = execution.getLastUpdated() != null
                    ? execution.getLastUpdated()
                    : execution.getStartTime();

            if (marker == null || marker.isAfter(staleCutoff)) {
                return true;
            }
            staleExecutionIds.add(execution.getId());
        }

        if (!staleExecutionIds.isEmpty()) {
            log.warn("Ignoring {} stale running execution(s) older than {} minute(s): {}",
                    staleExecutionIds.size(), runningStaleMinutes, staleExecutionIds);
        }

        return false;
    }

    private long fingerprint(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis() ^ Files.size(path);
        } catch (IOException e) {
            return System.currentTimeMillis();
        }
    }

    private void launchForFile(File file) {
        try {
            JobParameters params = new JobParametersBuilder()
                    .addString("inputFile", file.getAbsolutePath())
                    .addLong("timestamp", System.currentTimeMillis())
                    .toJobParameters();

            log.info("Launching agreementProcessingJob for file: {}", file.getAbsolutePath());
            jobLauncher.run(agreementProcessingJob, params);
            launchedFileFingerprints.put(file.getAbsolutePath(), fingerprint(file.toPath()));
        } catch (Exception e) {
            if (isBatchMetadataSqlError(e)) {
                if (metadataWarningLogged.compareAndSet(false, true)) {
                    log.warn("Cannot launch agreementProcessingJob because Spring Batch metadata tables are not accessible: {}", e.getMessage());
                } else {
                    log.debug("Skipping launch due to metadata SQL error: {}", e.getMessage());
                }
                return;
            }
            log.error("Failed to launch agreementProcessingJob for file: {}", file.getAbsolutePath(), e);
        }
    }

    private boolean isBatchMetadataSqlError(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null) {
                String normalized = message.toLowerCase(Locale.ROOT);
                if (normalized.contains("batch_job_execution") || normalized.contains("batch_job_instance")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }

    private String normalizedDirectoryPath(File dir) {
        return dir.toPath().toAbsolutePath().normalize().toString() + File.separator;
    }
}
