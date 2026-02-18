# Batch Developer Guide

This guide helps Java developers create new batch jobs that integrate with the centralized monitoring platform.

## Overview

When you create a new batch job using the `batch-common` library, your batch will automatically:

1. **Register** with the admin dashboard on startup
2. **Send heartbeats** every 30 seconds
3. **Report job/step metrics** (elapsed time, read/write/skip counts)
4. **Forward logs to Splunk** (file-based or HEC)
5. **Send email notifications** on failure

## Creating a New Batch Job

### Step 1: Create Maven Module

Create a new directory under `batch-jobs/` and add `pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.bank.batch</groupId>
        <artifactId>batch-platform-parent</artifactId>
        <version>1.0.0-SNAPSHOT</version>
        <relativePath>../../pom.xml</relativePath>
    </parent>

    <artifactId>my-batch-job</artifactId>

    <dependencies>
        <!-- This is all you need! -->
        <dependency>
            <groupId>com.bank.batch</groupId>
            <artifactId>batch-common</artifactId>
        </dependency>
        
        <!-- Add specific dependencies as needed -->
        <dependency>
            <groupId>org.springframework.kafka</groupId>
            <artifactId>spring-kafka</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

### Step 2: Create Spring Boot Application

```java
@SpringBootApplication
@EnableScheduling
public class MyBatchApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyBatchApplication.class, args);
    }
}
```

### Step 3: Configure the Job

```java
@Configuration
@RequiredArgsConstructor
public class MyJobConfig {

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    
    // These are auto-configured by batch-common
    private final MonitoringJobExecutionListener jobListener;
    private final MonitoringStepExecutionListener stepListener;

    @Bean
    public Job myJob(Step processStep) {
        return new JobBuilder("myJob", jobRepository)
            .incrementer(new RunIdIncrementer())
            .listener(jobListener)  // ← Enables monitoring
            .start(processStep)
            .build();
    }

    @Bean
    public Step processStep(
            ItemReader<InputData> reader,
            ItemProcessor<InputData, OutputData> processor,
            ItemWriter<OutputData> writer) {
            
        return new StepBuilder("processStep", jobRepository)
            .<InputData, OutputData>chunk(100, transactionManager)
            .reader(reader)
            .processor(processor)
            .writer(writer)
            .faultTolerant()
            .retryLimit(3)
            .retry(TransientException.class)
            .skipLimit(10)
            .skip(ValidationException.class)
            .listener(stepListener)  // ← Enables step metrics
            .build();
    }
}
```

### Step 4: Configure Application Properties

```yaml
# application.yml
spring:
  application:
    name: my-batch-job  # This is the batch ID in the dashboard

  datasource:
    url: jdbc:postgresql://localhost:5432/batchdb
    username: ${DB_USER}
    password: ${DB_PASSWORD}

  batch:
    jdbc:
      initialize-schema: never  # Use flyway/liquibase in production
    job:
      enabled: false  # Jobs triggered manually or by scheduler

server:
  port: 8082  # Each batch should use a unique port

# Batch Platform Configuration
batch:
  registry:
    enabled: true
    admin-url: http://batch-admin:8080
    heartbeat-interval: 30000
    
  splunk:
    enabled: true
    forwarding-mode: file
    log-directory: /var/log/batch/splunk
    sourcetype: batch:my-job
    
  notification:
    enabled: true
    notify-on-failure: true
    recipients:
      - my-team@example.com
      
  retry:
    max-retries: 3
    skip-limit: 100
```

## Common Patterns

### File Drop Processing

Watch a directory and process files as they arrive:

```java
@Component
@RequiredArgsConstructor
public class FileWatcher {

    private final JobLauncher jobLauncher;
    private final Job myJob;

    @Value("${batch.file.drop.directory}")
    private String dropDirectory;

    @EventListener(ApplicationReadyEvent.class)
    public void startWatching() throws IOException {
        Path dropPath = Paths.get(dropDirectory);
        WatchService watchService = FileSystems.getDefault().newWatchService();
        dropPath.register(watchService, StandardWatchEventKinds.ENTRY_CREATE);

        Executors.newSingleThreadExecutor().submit(() -> {
            while (true) {
                WatchKey key = watchService.take();
                for (WatchEvent<?> event : key.pollEvents()) {
                    Path file = dropPath.resolve((Path) event.context());
                    launchJob(file);
                }
                key.reset();
            }
        });
    }

    private void launchJob(Path file) {
        JobParameters params = new JobParametersBuilder()
            .addString("inputFile", file.toString())
            .addLong("timestamp", System.currentTimeMillis())
            .toJobParameters();
        
        jobLauncher.run(myJob, params);
    }
}
```

### Scheduled Job Execution

Run a job on a schedule:

```java
@Component
@RequiredArgsConstructor
public class ScheduledJobLauncher {

    private final JobLauncher jobLauncher;
    private final Job myJob;

    @Scheduled(cron = "0 0 2 * * ?")  // Every day at 2 AM
    public void runDaily() {
        JobParameters params = new JobParametersBuilder()
            .addLong("timestamp", System.currentTimeMillis())
            .toJobParameters();
        
        jobLauncher.run(myJob, params);
    }
}
```

### Kafka Consumer Batch

Process Kafka messages in batches:

```java
@Bean
public KafkaItemReader<String, MyEvent> kafkaReader(
        ConsumerFactory<String, MyEvent> consumerFactory) {
    
    Properties props = new Properties();
    props.put(ConsumerConfig.GROUP_ID_CONFIG, "batch-consumer");
    props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 500);

    return new KafkaItemReaderBuilder<String, MyEvent>()
        .name("kafkaReader")
        .consumerProperties(props)
        .topic("my-topic")
        .partitions(0, 1, 2)
        .saveState(true)  // Resume from last offset on restart
        .build();
}
```

### REST API Consumer

Fetch data from an API:

```java
@Component
public class ApiItemReader implements ItemReader<ApiRecord> {

    private final WebClient webClient;
    private Iterator<ApiRecord> currentBatch;
    private int currentPage = 0;

    @Override
    public ApiRecord read() {
        if (currentBatch == null || !currentBatch.hasNext()) {
            List<ApiRecord> records = fetchNextPage();
            if (records.isEmpty()) {
                return null;  // End of data
            }
            currentBatch = records.iterator();
        }
        return currentBatch.next();
    }

    private List<ApiRecord> fetchNextPage() {
        return webClient.get()
            .uri("/api/records?page={page}&size=100", currentPage++)
            .retrieve()
            .bodyToFlux(ApiRecord.class)
            .collectList()
            .block();
    }
}
```

## Error Handling

### Retry Configuration

```java
@Bean
public Step myStep(...) {
    return new StepBuilder("myStep", jobRepository)
        .<Input, Output>chunk(100, transactionManager)
        .reader(reader)
        .processor(processor)
        .writer(writer)
        .faultTolerant()
        // Retry transient errors
        .retryLimit(3)
        .retry(TransientDataAccessException.class)
        .retry(SocketTimeoutException.class)
        .backOffPolicy(new ExponentialBackOffPolicy())
        // Skip validation errors
        .skipLimit(100)
        .skip(ValidationException.class)
        // Never skip or retry these
        .noRetry(FatalException.class)
        .noSkip(FatalException.class)
        .build();
}
```

### Custom Error Handler

```java
@Component
public class CustomSkipListener implements SkipListener<Input, Output> {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void onSkipInRead(Throwable t) {
        log.warn("Skipped record during read: {}", t.getMessage());
    }

    @Override
    public void onSkipInProcess(Input item, Throwable t) {
        log.warn("Skipped record during process: {} - {}", item, t.getMessage());
        saveToErrorTable(item, t);
    }

    @Override
    public void onSkipInWrite(Output item, Throwable t) {
        log.warn("Skipped record during write: {} - {}", item, t.getMessage());
    }

    private void saveToErrorTable(Input item, Throwable t) {
        jdbcTemplate.update(
            "INSERT INTO batch_errors (item_id, error_message, timestamp) VALUES (?, ?, ?)",
            item.getId(), t.getMessage(), LocalDateTime.now()
        );
    }
}
```

## Testing

### Unit Testing Jobs

```java
@SpringBatchTest
@SpringBootTest
class MyJobTest {

    @Autowired
    private JobLauncherTestUtils jobLauncherTestUtils;

    @Test
    void testJob() throws Exception {
        JobExecution execution = jobLauncherTestUtils.launchJob();
        
        assertEquals(BatchStatus.COMPLETED, execution.getStatus());
        assertEquals(100, execution.getStepExecutions()
            .iterator().next().getWriteCount());
    }

    @Test
    void testStep() throws Exception {
        JobExecution execution = jobLauncherTestUtils.launchStep("processStep");
        
        assertEquals(BatchStatus.COMPLETED, execution.getStatus());
    }
}
```

## Deployment Checklist

- [ ] Set unique `spring.application.name`
- [ ] Set unique `server.port`
- [ ] Configure database connection
- [ ] Configure `batch.registry.admin-url`
- [ ] Configure Splunk log directory
- [ ] Set up notification recipients
- [ ] Create systemd service file
- [ ] Test job execution manually
- [ ] Verify job appears in dashboard
- [ ] Verify Splunk logs are forwarded

## Troubleshooting

### Job Not Appearing in Dashboard

1. Check `batch.registry.enabled` is `true`
2. Verify admin URL is correct
3. Check network connectivity to admin
4. Look for registration errors in logs

### Job Stuck in STARTED Status

1. Check for long-running queries
2. Verify transaction timeout settings
3. Check for deadlocks in database
4. Review step metrics for bottlenecks

### High Skip Count

1. Review skip listener logs
2. Check error table for patterns
3. Validate input data format
4. Adjust skip limit if appropriate

### Memory Issues

1. Reduce chunk size
2. Use streaming readers
3. Tune JVM heap settings
4. Consider partitioning large jobs
