package com.bank.batch.agreement.service;

import com.bank.batch.agreement.entity.BatchJobRegistry;
import com.bank.batch.agreement.repository.BatchJobRegistryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class BatchRegistryService {

    private final BatchJobRegistryRepository registryRepository;

    public BatchRegistryService(BatchJobRegistryRepository registryRepository) {
        this.registryRepository = registryRepository;
    }

    public void registerJob(String jobName, String description, int concurrentThreads,
                            int chunkSize, int threadPoolSize) {
        BatchJobRegistry existingJob = registryRepository.findByJobName(jobName).orElse(null);

        if (existingJob == null) {
            BatchJobRegistry jobRegistry = BatchJobRegistry.builder()
                    .jobName(jobName)
                    .description(description)
                    .enabled(true)
                    .concurrentThreads(concurrentThreads)
                    .chunkSize(chunkSize)
                    .threadPoolSize(threadPoolSize)
                    .notificationEnabled(true)
                    .emailEnabled(false)
                    .emailRecipients("")
                    .isRunning(false)
                    .build();

            registryRepository.save(jobRegistry);
            log.info("Registered new batch job: {}", jobName);
        } else {
            log.info("Batch job already registered: {}", jobName);
        }
    }

    public BatchJobRegistry getJobConfig(String jobName) {
        return registryRepository.findByJobName(jobName)
                .orElse(null);
    }

    public boolean isJobEnabled(String jobName) {
        BatchJobRegistry jobConfig = getJobConfig(jobName);
        return jobConfig != null && jobConfig.getEnabled();
    }

    public boolean isJobRunning(String jobName) {
        BatchJobRegistry jobConfig = getJobConfig(jobName);
        return jobConfig != null && jobConfig.getIsRunning() != null && jobConfig.getIsRunning();
    }

    public void markJobAsRunning(String jobName, boolean isRunning) {
        BatchJobRegistry jobConfig = getJobConfig(jobName);
        if (jobConfig != null) {
            jobConfig.setIsRunning(isRunning);
            registryRepository.save(jobConfig);
            log.info("Marked job {} as running: {}", jobName, isRunning);
        }
    }

    public void updateJobConfiguration(String jobName, Integer concurrentThreads,
                                        Integer chunkSize, Integer threadPoolSize) {
        BatchJobRegistry jobConfig = getJobConfig(jobName);
        if (jobConfig != null) {
            if (jobConfig.getIsRunning() != null && jobConfig.getIsRunning()) {
                throw new IllegalStateException("Cannot update configuration while job is running");
            }

            if (concurrentThreads != null) {
                jobConfig.setConcurrentThreads(concurrentThreads);
            }
            if (chunkSize != null) {
                jobConfig.setChunkSize(chunkSize);
            }
            if (threadPoolSize != null) {
                jobConfig.setThreadPoolSize(threadPoolSize);
            }

            registryRepository.save(jobConfig);
            log.info("Updated configuration for job: {}", jobName);
        }
    }

    public void updateEmailConfiguration(String jobName, Boolean emailEnabled, String emailRecipients) {
        BatchJobRegistry jobConfig = getJobConfig(jobName);
        if (jobConfig != null) {
            if (emailEnabled != null) {
                jobConfig.setEmailEnabled(emailEnabled);
            }
            if (emailRecipients != null) {
                jobConfig.setEmailRecipients(emailRecipients);
            }

            registryRepository.save(jobConfig);
            log.info("Updated email configuration for job: {}", jobName);
        }
    }
}
