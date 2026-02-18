# Agreement Processor Batch - Setup Guide

## Quick Start

### 1. Prerequisites Installation

#### PostgreSQL Setup
```bash
# Install PostgreSQL (if not already installed)
# Create database and schema
psql -U postgres
CREATE DATABASE appdb;
\c appdb
CREATE SCHEMA drum;
\q
```

#### Kafka Setup
```bash
# Download and start Kafka (if not already running)
# Start ZooKeeper
bin/zookeeper-server-start.sh config/zookeeper.properties

# Start Kafka Server
bin/kafka-server-start.sh config/server.properties

# Create topic (optional - will auto-create)
bin/kafka-topics.sh --create --topic agreement-records --bootstrap-server localhost:9092 --partitions 3 --replication-factor 1
```

### 2. Database Initialization

Run the schema creation script:
```bash
psql -U admin -d appdb -f src/main/resources/schema.sql
```

Or let Spring Boot auto-create tables by running the application with:
```yaml
spring.jpa.hibernate.ddl-auto=update
```

### 3. Application Configuration

Copy the template configuration:
```bash
cp src/main/resources/application.properties.template src/main/resources/application.properties
```

Edit `application.properties` with your specific settings.

### 4. Mock Generate API (for testing)

If you don't have the Generate API running, create a simple mock:

```bash
# Create a simple Spring Boot app or use a mock server
# Example using json-server (Node.js):

npm install -g json-server
```

Create `db.json`:
```json
{
  "generate": [
    { "id": "AGR001", "name": "John Doe" },
    { "id": "AGR002", "name": "Jane Smith" },
    { "id": "AGR003", "name": "Bob Johnson" }
  ]
}
```

Start mock server:
```bash
json-server --watch db.json --port 7070 --routes routes.json
```

Create `routes.json`:
```json
{
  "/api/generate/:id": "/generate?id=:id"
}
```

### 5. Build and Run

```bash
# Build the application
cd batch-platform
mvn clean install

# Run the batch job
cd batch-jobs/agreement-processor-batch
mvn spring-boot:run

# Or run the JAR
java -jar target/agreement-processor-batch-1.0.0-SNAPSHOT.jar
```

## Input File Format

Create CSV files in the `input` directory with one agreement ID per line:

```csv
AGR001
AGR002
AGR003
AGR004
AGR005
```

**Note**:
- No headers in the CSV file
- One agreement ID per line
- Files must have `.csv` extension
- Place files in the directory specified by `batch.input.directory`

## Testing the Application

### 1. Check Database Records

```sql
-- View processed records
SELECT * FROM drum.agreement_records ORDER BY created_at DESC LIMIT 10;

-- View failed records
SELECT * FROM drum.bad_records ORDER BY created_at DESC LIMIT 10;

-- Check batch execution status
SELECT * FROM drum.batch_job_execution ORDER BY create_time DESC LIMIT 5;

-- View job statistics
SELECT
    bje.job_execution_id,
    bje.status,
    bje.start_time,
    bje.end_time,
    bse.read_count,
    bse.write_count,
    bse.commit_count,
    bse.rollback_count
FROM drum.batch_job_execution bje
JOIN drum.batch_step_execution bse ON bje.job_execution_id = bse.job_execution_id
ORDER BY bje.start_time DESC;
```

### 2. Monitor Kafka Messages

```bash
# Consumer to see published messages
kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic agreement-records \
  --from-beginning \
  --property print.timestamp=true

# Expected output format:
# AGR001,2024-02-11T10:30:45.123Z,John Doe
# AGR002,2024-02-11T10:30:46.456Z,Jane Smith
```

### 3. Check Application Logs

The application will output detailed logs:
```
====================================================
BATCH JOB STARTED: agreementProcessingJob (Execution ID: 1)
====================================================
Reading from file: /path/to/input/sample-agreements.csv
Processing agreement ID: AGR001 from line: 1
Calling Time API: https://time.now/developer/api/timezone/Europe/London
Received UTC datetime: 2024-02-11T10:30:45.123Z
Calling Generate API: http://localhost:7070/api/generate/AGR001
Received name: John Doe
Saved record to database: AgreementRecord(id=1, agreement=AGR001, time=2024-02-11T10:30:45.123Z, name=John Doe)
Sending record to Kafka topic agreement-records: AGR001,2024-02-11T10:30:45.123Z,John Doe
Sent message=[AGR001,2024-02-11T10:30:45.123Z,John Doe] with offset=[0]
====================================================
BATCH JOB COMPLETED: agreementProcessingJob
Execution ID: 1
Status: COMPLETED
Records Processed: 10
Records Failed: 0
====================================================
```

## Performance Tuning

### Adjust Parallel Processing

Edit `application.yml`:
```yaml
batch:
  processing:
    chunk-size: 200              # Increase for larger batches
    thread-pool-size: 10         # More worker threads
    concurrent-threads: 8        # More concurrent processing
```

### Database Connection Pool

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20      # Increase for more connections
      minimum-idle: 10
```

### Kafka Producer Optimization

```yaml
spring:
  kafka:
    producer:
      batch-size: 32768          # Larger batch size
      linger-ms: 10              # Wait longer to batch more messages
      compression-type: snappy   # Enable compression
```

## Error Scenarios and Handling

### Scenario 1: Time API is Down
- Records will be skipped and saved to `bad_records` table
- Error type: `PROCESS_ERROR`
- Batch continues processing remaining records

### Scenario 2: Generate API Returns 404
- Record is skipped and logged to `bad_records`
- Error message will contain HTTP status code
- Batch continues

### Scenario 3: Kafka is Down
- Records will be saved to database but Kafka publishing fails
- Error type: `WRITE_ERROR`
- Record is saved to `bad_records` table

### Scenario 4: Invalid CSV Format
- Malformed lines are skipped
- Error type: `READ_ERROR`
- Saved to `bad_records` table

## Reprocessing Failed Records

Query failed records:
```sql
SELECT * FROM drum.bad_records WHERE error_type = 'PROCESS_ERROR';
```

Create a new input file with failed agreement IDs:
```bash
psql -U admin -d appdb -t -c "SELECT raw_data FROM drum.bad_records WHERE error_type = 'PROCESS_ERROR'" > input/retry.csv
```

Re-run the batch job.

## Scheduling the Batch Job

### Option 1: Cron (Linux/Mac)
```bash
# Edit crontab
crontab -e

# Run daily at 2 AM
0 2 * * * cd /path/to/batch-jobs/agreement-processor-batch && java -jar target/agreement-processor-batch-1.0.0-SNAPSHOT.jar
```

### Option 2: Spring Scheduling
Add to your application:
```java
@EnableScheduling
@Configuration
public class SchedulerConfig {

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    private Job agreementProcessingJob;

    @Scheduled(cron = "0 0 2 * * ?") // Daily at 2 AM
    public void runBatch() throws Exception {
        JobParameters params = new JobParametersBuilder()
            .addLong("time", System.currentTimeMillis())
            .toJobParameters();
        jobLauncher.run(agreementProcessingJob, params);
    }
}
```

## Monitoring and Alerts

### Database Queries for Monitoring

```sql
-- Today's batch runs
SELECT
    job_execution_id,
    status,
    start_time,
    end_time,
    EXTRACT(EPOCH FROM (end_time - start_time)) as duration_seconds
FROM drum.batch_job_execution
WHERE DATE(start_time) = CURRENT_DATE;

-- Failed records today
SELECT COUNT(*) as failed_count
FROM drum.bad_records
WHERE DATE(created_at) = CURRENT_DATE;

-- Success rate
SELECT
    (SELECT COUNT(*) FROM drum.agreement_records WHERE DATE(created_at) = CURRENT_DATE) as success,
    (SELECT COUNT(*) FROM drum.bad_records WHERE DATE(created_at) = CURRENT_DATE) as failed;
```

## Troubleshooting

### Common Issues

1. **"No CSV files found in input directory"**
   - Check that files exist in the input directory
   - Ensure files have `.csv` extension
   - Verify the path in application.yml

2. **"Connection refused" to Kafka**
   - Verify Kafka is running: `netstat -an | grep 9092`
   - Check bootstrap-servers configuration
   - Ensure no firewall blocking

3. **Database connection timeout**
   - Check PostgreSQL is running
   - Verify credentials in application.yml
   - Test connection: `psql -U admin -d appdb`

4. **API timeout errors**
   - Increase timeout values in configuration
   - Check API availability
   - Review network connectivity

### Enable Debug Logging

```yaml
logging:
  level:
    com.bank.batch.agreement: DEBUG
    org.springframework.batch: DEBUG
    org.springframework.kafka: DEBUG
```

## Production Deployment

### Environment-Specific Configuration

Create profiles:
- `application-dev.yml`
- `application-test.yml`
- `application-prod.yml`

Run with profile:
```bash
java -jar agreement-processor-batch-1.0.0-SNAPSHOT.jar --spring.profiles.active=prod
```

### Security Considerations

1. **Externalize Credentials**
   ```bash
   java -jar app.jar \
     --spring.datasource.username=${DB_USER} \
     --spring.datasource.password=${DB_PASS}
   ```

2. **Enable SSL for Kafka**
   ```yaml
   spring.kafka.properties.security.protocol=SSL
   spring.kafka.properties.ssl.truststore.location=/path/to/truststore.jks
   ```

3. **Database Connection Encryption**
   ```yaml
   spring.datasource.url=jdbc:postgresql://localhost:5432/appdb?ssl=true&sslmode=require
   ```

### Health Checks

Add actuator dependency and expose health endpoint:
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  health:
    db:
      enabled: true
    kafka:
      enabled: true
```

Check: `curl http://localhost:8080/actuator/health`
