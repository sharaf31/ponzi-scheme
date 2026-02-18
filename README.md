# Batch Processing Platform

Enterprise-grade batch processing platform for air-gapped Linux environments running on plain JVM (no Docker/Kubernetes required).

## Features

- ✅ **Centralized Monitoring Dashboard** - Real-time job monitoring with WebSocket updates
- ✅ **Auto-Registration** - Batches automatically register with admin on startup
- ✅ **Retry & Recovery** - Configurable retry policies with exponential backoff
- ✅ **Rollback Support** - Transaction-based rollback on failure
- ✅ **Elapsed Time Tracking** - Job and step-level timing metrics
- ✅ **Splunk Integration** - File-based or HEC forwarding for logging
- ✅ **Email Notifications** - Alerts on job failures and completions
- ✅ **Database Access** - Spring Data JPA integration
- ✅ **Kafka Support** - Consumer and producer capabilities
- ✅ **REST API Integration** - WebClient-based API consumption

## Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                    BATCH ADMIN DASHBOARD                            │
│  • Real-time job status    • Execution history    • Notifications   │
└──────────────────────────────────┬──────────────────────────────────┘
                                   │
         ┌─────────────────────────┼─────────────────────────┐
         ▼                         ▼                         ▼
┌─────────────────┐     ┌─────────────────┐     ┌─────────────────┐
│ File Processor  │     │ Kafka Consumer  │     │   API Sync      │
│     Batch       │     │     Batch       │     │     Batch       │
│                 │     │                 │     │                 │
│ Auto-registers  │     │ Auto-registers  │     │ Auto-registers  │
│ on startup      │     │ on startup      │     │ on startup      │
└─────────────────┘     └─────────────────┘     └─────────────────┘
```

## Quick Start

For Docker-based local infrastructure (your PostgreSQL + Kafka compose setup), see:

`docs/local-infra-setup.md`

### Prerequisites

- Java 17+
- Maven 3.8+
- PostgreSQL (or H2 for development)

### Build

```bash
cd batch-platform
mvn clean install
```

### Run Batch Admin (Monitoring Dashboard)

```bash
cd batch-admin
java -jar target/batch-admin-1.0.0-SNAPSHOT.jar
```

Access dashboard at: http://localhost:8080

### Run a Batch Job

```bash
cd batch-jobs/file-processor-batch
java -jar target/file-processor-batch-1.0.0-SNAPSHOT.jar
```

The batch will automatically register with the admin dashboard.

## Project Structure

```
batch-platform/
├── pom.xml                          # Parent POM
├── batch-common/                    # Shared library (auto-registration, monitoring, logging)
│   └── src/main/java/com/bank/batch/common/
│       ├── config/                  # Auto-configuration classes
│       ├── registry/                # Registration & heartbeat
│       ├── monitoring/              # Job/Step listeners
│       ├── notification/            # Email notifications
│       ├── logging/                 # Splunk forwarders
│       └── model/                   # DTOs and events
├── batch-admin/                     # Centralized monitoring dashboard
│   └── src/main/java/com/bank/batch/admin/
│       ├── controller/              # REST & Web controllers
│       ├── service/                 # Business logic
│       ├── repository/              # JPA repositories
│       └── model/                   # Entity classes
├── batch-jobs/                      # Individual batch applications
│   ├── file-processor-batch/        # File processing example
│   ├── kafka-consumer-batch/        # Kafka consumer example
│   └── api-sync-batch/              # API sync example
├── docs/                            # Documentation
└── scripts/                         # Deployment scripts
```

## Configuration

### Batch Application Configuration

Each batch application uses `application.yml`:

```yaml
spring:
  application:
    name: my-batch-job

# Batch Platform Configuration
batch:
  registry:
    enabled: true
    admin-url: http://batch-admin-server:8080
    heartbeat-interval: 30000

  splunk:
    enabled: true
    forwarding-mode: file                    # 'file' or 'hec'
    log-directory: /var/log/batch/splunk
    sourcetype: batch:my-job

  notification:
    enabled: true
    notify-on-failure: true
    recipients:
      - alerts@example.com

  retry:
    max-retries: 3
    initial-interval: 1s
    multiplier: 2.0
    max-interval: 30s
    skip-limit: 100
```

### Database Configuration

For production (PostgreSQL):

```yaml
spring:
  datasource:
    url: jdbc:postgresql://db-server:5432/batchdb
    username: ${DB_USER}
    password: ${DB_PASSWORD}
```

## Creating a New Batch Job

### 1. Create Maven Module

```xml
<parent>
    <groupId>com.bank.batch</groupId>
    <artifactId>batch-platform-parent</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</parent>

<artifactId>my-new-batch</artifactId>

<dependencies>
    <dependency>
        <groupId>com.bank.batch</groupId>
        <artifactId>batch-common</artifactId>
    </dependency>
</dependencies>
```

### 2. Create Job Configuration

```java
@Configuration
@RequiredArgsConstructor
public class MyJobConfig {

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final MonitoringJobExecutionListener jobListener;
    private final MonitoringStepExecutionListener stepListener;

    @Bean
    public Job myJob(Step myStep) {
        return new JobBuilder("myJob", jobRepository)
            .incrementer(new RunIdIncrementer())
            .listener(jobListener)  // Auto-reports to admin
            .start(myStep)
            .build();
    }

    @Bean
    public Step myStep(ItemReader<Input> reader,
                       ItemProcessor<Input, Output> processor,
                       ItemWriter<Output> writer) {
        return new StepBuilder("myStep", jobRepository)
            .<Input, Output>chunk(100, transactionManager)
            .reader(reader)
            .processor(processor)
            .writer(writer)
            .faultTolerant()
            .retryLimit(3)
            .retry(TransientException.class)
            .listener(stepListener)  // Auto-reports step metrics
            .build();
    }
}
```

### 3. Configure Application

```yaml
spring:
  application:
    name: my-new-batch

batch:
  registry:
    enabled: true
    admin-url: http://localhost:8080
```

The batch will **automatically register** with the monitoring dashboard on startup.

## Splunk Integration

### File-Based Forwarding (Recommended for Air-Gapped)

Configure Splunk Universal Forwarder to monitor the log directory:

```yaml
batch:
  splunk:
    enabled: true
    forwarding-mode: file
    log-directory: /var/log/batch/splunk
    sourcetype: batch:events
```

Splunk inputs.conf:
```ini
[monitor:///var/log/batch/splunk]
sourcetype = batch:events
index = batch_logs
```

### HTTP Event Collector (HEC)

For environments with internal network access:

```yaml
batch:
  splunk:
    enabled: true
    forwarding-mode: hec
    hec-url: https://splunk-server:8088/services/collector
    hec-token: ${SPLUNK_HEC_TOKEN}
```

## API Reference

### Batch Admin REST API

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/batches` | GET | List all registered batches |
| `/api/batches/{id}` | GET | Get batch details |
| `/api/batches/{id}/executions` | GET | Get execution history |
| `/api/batches/{id}/stats` | GET | Get batch statistics |
| `/api/batches/running-jobs` | GET | List running jobs |
| `/api/batches/register` | POST | Register a batch (called by batches) |
| `/api/batches/heartbeat` | POST | Receive heartbeat (called by batches) |
| `/api/events/job-start` | POST | Record job start |
| `/api/events/job-completion` | POST | Record job completion |

### WebSocket Topics

| Topic | Description |
|-------|-------------|
| `/topic/batches/registered` | New batch registered |
| `/topic/batches/deregistered` | Batch deregistered |
| `/topic/jobs/started` | Job started |
| `/topic/jobs/completed` | Job completed |

## Production Deployment

### Systemd Service (Batch Admin)

```ini
[Unit]
Description=Batch Admin Dashboard
After=network.target postgresql.service

[Service]
Type=simple
User=batchuser
WorkingDirectory=/opt/batch-platform/admin
ExecStart=/usr/bin/java -Xmx512m -jar batch-admin.jar
Restart=always
RestartSec=10
Environment=SPRING_PROFILES_ACTIVE=prod

[Install]
WantedBy=multi-user.target
```

### Systemd Service (Batch Job)

```ini
[Unit]
Description=File Processor Batch
After=network.target postgresql.service batch-admin.service

[Service]
Type=simple
User=batchuser
WorkingDirectory=/opt/batch-platform/jobs/file-processor
ExecStart=/usr/bin/java -Xmx1g -jar file-processor-batch.jar
Restart=always
RestartSec=10
Environment=SPRING_PROFILES_ACTIVE=prod

[Install]
WantedBy=multi-user.target
```

## Monitoring Metrics

The platform tracks these metrics for each job:

- **Elapsed Time** - Total job and step duration
- **Read Count** - Items read from source
- **Write Count** - Items written to destination
- **Skip Count** - Items skipped due to errors
- **Rollback Count** - Transaction rollbacks
- **Retry Count** - Retry attempts made

## Troubleshooting

### Batch Not Registering

1. Check admin URL configuration
2. Verify network connectivity
3. Check batch-admin logs for errors

### Job Failures

1. Check job execution logs in Splunk
2. View execution details in dashboard
3. Check `failureException` field in job log

### Memory Issues

Tune JVM settings:
```bash
java -Xmx2g -XX:+UseG1GC -jar batch-app.jar
```

## License

Proprietary - Internal Use Only
