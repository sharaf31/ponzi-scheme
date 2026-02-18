package com.bank.batch.common.config;

import com.bank.batch.common.logging.SplunkFileForwarder;
import com.bank.batch.common.logging.SplunkForwarder;
import com.bank.batch.common.logging.SplunkHecForwarder;
import com.bank.batch.common.monitoring.MonitoringJobExecutionListener;
import com.bank.batch.common.monitoring.MonitoringStepExecutionListener;
import com.bank.batch.common.notification.NotificationClient;
import com.bank.batch.common.registry.BatchHeartbeat;
import com.bank.batch.common.registry.BatchRegistryClient;
import org.springframework.batch.core.configuration.JobRegistry;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.support.SimpleJobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.web.client.RestTemplate;

@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties({
    BatchRegistryProperties.class,
    NotificationProperties.class,
    SplunkProperties.class,
    RetryProperties.class
})
public class BatchAutoConfiguration implements SchedulingConfigurer {

    private final ObjectProvider<BatchHeartbeat> batchHeartbeatProvider;
    private final BatchRegistryProperties batchRegistryProperties;

    public BatchAutoConfiguration(
            ObjectProvider<BatchHeartbeat> batchHeartbeatProvider,
            BatchRegistryProperties batchRegistryProperties) {
        this.batchHeartbeatProvider = batchHeartbeatProvider;
        this.batchRegistryProperties = batchRegistryProperties;
    }

    /**
     * Registers the heartbeat as a fixed-delay task using the Duration from
     * BatchRegistryProperties. This avoids the @Scheduled annotation's
     * fixedDelayString limitation (it only accepts plain millisecond longs,
     * not ISO-8601 / Spring Boot Duration strings like "30s").
     */
    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        BatchHeartbeat batchHeartbeat = batchHeartbeatProvider.getIfAvailable();
        if (batchHeartbeat != null) {
            taskRegistrar.addFixedDelayTask(
                batchHeartbeat::sendHeartbeat,
                batchRegistryProperties.getHeartbeatInterval()
            );
        }
    }

    /**
     * Dedicated scheduler thread pool for heartbeat and other periodic tasks.
     * Without this, Spring uses a single-threaded default scheduler that gets
     * starved when batch worker threads (batch-1..N) are all busy or sleeping.
     */
    @Bean
    @ConditionalOnMissingBean(TaskScheduler.class)
    public TaskScheduler batchTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("batch-scheduler-");
        scheduler.setWaitForTasksToCompleteOnShutdown(false);
        scheduler.initialize();
        return scheduler;
    }

    @Bean
    @ConditionalOnMissingBean
    public RestTemplate batchRestTemplate(BatchRegistryProperties properties) {
        return new RestTemplateBuilder()
            .setConnectTimeout(properties.getConnectTimeout())
            .setReadTimeout(properties.getReadTimeout())
            .build();
    }

    @Bean
    @ConditionalOnProperty(name = "batch.registry.enabled", havingValue = "true", matchIfMissing = true)
    public BatchRegistryClient batchRegistryClient(
            BatchRegistryProperties properties,
            RestTemplate batchRestTemplate,
            ApplicationContext applicationContext) {
        return new BatchRegistryClient(properties, batchRestTemplate, applicationContext);
    }

    @Bean
    @ConditionalOnProperty(name = "batch.registry.enabled", havingValue = "true", matchIfMissing = true)
    public BatchHeartbeat batchHeartbeat(
            BatchRegistryClient registryClient,
            JobExplorer jobExplorer,
            BatchRegistryProperties properties) {
        return new BatchHeartbeat(registryClient, jobExplorer, properties);
    }

    @Bean
    @ConditionalOnProperty(name = "batch.splunk.enabled", havingValue = "true", matchIfMissing = true)
    public SplunkForwarder splunkForwarder(SplunkProperties properties) {
        if ("hec".equalsIgnoreCase(properties.getForwardingMode())) {
            return new SplunkHecForwarder(properties);
        }
        return new SplunkFileForwarder(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public SplunkForwarder noopSplunkForwarder() {
        return event -> {}; // No-op forwarder when disabled
    }

    @Bean
    @ConditionalOnMissingBean
    public NotificationClient notificationClient(
            NotificationProperties properties,
            ObjectProvider<JavaMailSender> mailSenderProvider) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        return new NotificationClient(properties, mailSender);
    }

    @Bean
    @ConditionalOnMissingBean
    public MonitoringJobExecutionListener monitoringJobListener(
            SplunkForwarder splunkForwarder,
            ObjectProvider<BatchRegistryClient> registryClientProvider,
            ObjectProvider<NotificationClient> notificationClientProvider) {
        return new MonitoringJobExecutionListener(
                registryClientProvider.getIfAvailable(),
                notificationClientProvider.getIfAvailable(),
                splunkForwarder
        );
    }

    @Bean
    public MonitoringStepExecutionListener monitoringStepListener(
            SplunkForwarder splunkForwarder) {
        return new MonitoringStepExecutionListener(splunkForwarder);
    }
}
