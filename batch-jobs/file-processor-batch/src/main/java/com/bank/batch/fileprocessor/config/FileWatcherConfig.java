package com.bank.batch.fileprocessor.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
@RequiredArgsConstructor
@Slf4j
public class FileWatcherConfig {

    private final JobLauncher jobLauncher;
    private final Job fileProcessorJob;

    @Value("${batch.file.drop.directory:/tmp/batch/input}")
    private String dropDirectory;

    @Value("${batch.file.watcher.enabled:true}")
    private boolean watcherEnabled;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @EventListener(ApplicationReadyEvent.class)
    public void startWatching() {
        if (!watcherEnabled) {
            log.info("File watcher is disabled");
            return;
        }

        Path dropPath = Paths.get(dropDirectory);
        try {
            Files.createDirectories(dropPath);
            log.info("Watching directory for new files: {}", dropPath);

            executor.submit(() -> watchDirectory(dropPath));
        } catch (IOException e) {
            log.error("Failed to create drop directory: {}", dropDirectory, e);
        }
    }

    private void watchDirectory(Path dropPath) {
        try (WatchService watchService = FileSystems.getDefault().newWatchService()) {
            dropPath.register(watchService, StandardWatchEventKinds.ENTRY_CREATE);

            while (true) {
                WatchKey key = watchService.take();

                for (WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE) {
                        Path filePath = dropPath.resolve((Path) event.context());

                        // Wait for file to be fully written
                        if (isFileReady(filePath)) {
                            launchJob(filePath);
                        }
                    }
                }

                if (!key.reset()) {
                    log.warn("Watch key no longer valid");
                    break;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.info("File watcher interrupted");
        } catch (IOException e) {
            log.error("Error watching directory", e);
        }
    }

    private boolean isFileReady(Path filePath) {
        // Wait up to 5 seconds for file to be ready
        for (int i = 0; i < 10; i++) {
            try {
                Thread.sleep(500);
                if (Files.isReadable(filePath) && Files.size(filePath) > 0) {
                    return true;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            } catch (IOException e) {
                // File not ready yet
            }
        }
        return false;
    }

    private void launchJob(Path filePath) {
        try {
            log.info("Launching job for file: {}", filePath);

            JobParameters params = new JobParametersBuilder()
                .addString("inputFile", filePath.toString())
                .addLong("timestamp", System.currentTimeMillis())
                .toJobParameters();

            jobLauncher.run(fileProcessorJob, params);
        } catch (Exception e) {
            log.error("Failed to launch job for file: {}", filePath, e);
        }
    }
}
