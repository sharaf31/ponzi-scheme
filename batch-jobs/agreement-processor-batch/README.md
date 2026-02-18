# Agreement Processor Batch Job

## Overview
This Spring Batch application processes agreement files from an input directory, enriches them with data from external APIs, stores the results in a PostgreSQL database, and publishes records to Kafka.

## Features

### 1. File Processing
- Reads agreement IDs from CSV files in the `input` directory
- Each line in the CSV file contains one agreement ID

### 2. API Integration
- **Time API**: Fetches current UTC datetime from `https://time.now/developer/api/timezone/Europe/London`
- **Generate API**: Calls `http://localhost:7070/api/generate/{ID}` to get the name for each agreement ID

### 3. Database Storage
- **Agreement Records Table**: Stores successfully processed records with columns:
  - `agreement`: Agreement ID from the input file
  - `time`: UTC datetime from Time API
  - `name`: Name from Generate API

- **Bad Records Table**: Stores failed records with error details
  - `raw_data`: Original data that failed processing
  - `error_message`: Error message
  - `error_type`: Type of error (READ_ERROR, PROCESS_ERROR, WRITE_ERROR)

- **Batch Job Registry Table**: Registers and configures batch jobs
  - Job metadata and configuration
  - Worker thread configuration
  - Notification settings

### 4. Kafka Publishing
- Publishes successfully processed records to Kafka topic: `agreement-records`
- Format: CSV (Agreement,Time,Name)
- Example: `AGR001,2024-02-11T10:30:45Z,John Doe`

### 5. Error Handling
- Fault-tolerant processing with skip policy
- Failed records are captured in the `bad_records` table
- Errors during API calls are logged and skipped
- Job continues processing remaining records even if some fail

### 6. Batch Registration
- Jobs are automatically registered in the `batch_job_registry` table
- Configuration includes:
  - Concurrent threads
  - Chunk size
  - Notification preferences
  - Enabled/disabled status

### 7. Parallel Processing
- Configurable thread pool for parallel processing
- Chunk-based processing (default: 100 records per chunk)
- Throttle limit for concurrent threads (default: 4)
- Thread pool size: 5 workers

### 8. Batch Notifications
- Job start notification
- Job completion notification with statistics
- Job failure notification with error details
- Configurable log-based notifications (email support can be added)

## Configuration

### Database
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/appdb?currentSchema=drum
    username: admin
    password: admin123
```

### Kafka
```yaml
spring:
  kafka:
    bootstrap-servers: localhost:9092
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.apache.kafka.common.serialization.StringSerializer
```

### Batch Processing
```yaml
batch:
  input:
    directory: ./input
    file-pattern: "*.csv"
  processing:
    chunk-size: 100
    thread-pool-size: 5
    concurrent-threads: 4
```

### API Endpoints
```yaml
api:
  timezone:
    url: https://time.now/developer/api/timezone/Europe/London
  generate:
    url: http://localhost:7070/api/generate
```

## Prerequisites

1. **PostgreSQL Database**
   - Running on `localhost:5432`
   - Database: `appdb`
   - Schema: `drum`
   - User: `admin` / Password: `admin123`

2. **Kafka**
   - Running on `localhost:9092`
   - Topic: `agreement-records` (will be auto-created if not exists)

3. **Generate API**
   - Running on `http://localhost:7070`
   - Endpoint: `/api/generate/{ID}`
   - Response should include a `name` field

4. **Time API**
   - Access to `https://time.now/developer/api/timezone/Europe/London`
   - Response should include a `utc_datetime` field

## Database Schema

The application will auto-create the following tables in the `drum` schema:

```sql
-- Agreement Records
CREATE TABLE drum.agreement_records (
    id BIGSERIAL PRIMARY KEY,
    agreement TEXT,
    time TEXT,
    name TEXT,
    created_at TIMESTAMP,
    job_execution_id BIGINT
);

-- Bad Records
CREATE TABLE drum.bad_records (
    id BIGSERIAL PRIMARY KEY,
    raw_data TEXT,
    error_message TEXT,
    error_type VARCHAR(50),
    created_at TIMESTAMP,
    job_execution_id BIGINT
);

-- Batch Job Registry
CREATE TABLE drum.batch_job_registry (
    id BIGSERIAL PRIMARY KEY,
    job_name VARCHAR(255) UNIQUE NOT NULL,
    description TEXT,
    enabled BOOLEAN,
    concurrent_threads INTEGER,
    chunk_size INTEGER,
    notification_enabled BOOLEAN,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

-- Spring Batch Metadata Tables (auto-created in drum schema)
-- BATCH_JOB_INSTANCE
-- BATCH_JOB_EXECUTION
-- BATCH_STEP_EXECUTION
-- etc.
```

## How to Run

### 1. Build the Application
```bash
cd batch-platform
mvn clean install
```

### 2. Prepare Input File
Place your CSV file with agreement IDs in the `input` directory:
```bash
cd batch-jobs/agreement-processor-batch/input
# Create or copy your CSV file here
```

Sample CSV format:
```
AGR001
AGR002
AGR003
```

### 3. Start Dependencies
```bash
# Start PostgreSQL
# Start Kafka
# Start the Generate API on port 7070
```

### 4. Run the Batch Job
```bash
cd batch-jobs/agreement-processor-batch
mvn spring-boot:run
```

Or run the JAR:
```bash
java -jar target/agreement-processor-batch-1.0.0-SNAPSHOT.jar
```

## Monitoring

### View Batch Execution Status
Query the Spring Batch metadata tables:
```sql
SELECT * FROM drum.batch_job_execution ORDER BY create_time DESC;
SELECT * FROM drum.batch_step_execution ORDER BY start_time DESC;
```

### View Processed Records
```sql
SELECT * FROM drum.agreement_records ORDER BY created_at DESC;
```

### View Failed Records
```sql
SELECT * FROM drum.bad_records ORDER BY created_at DESC;
```

### Check Kafka Messages
```bash
kafka-console-consumer --bootstrap-server localhost:9092 --topic agreement-records --from-beginning
```

## Processing Flow

1. **Read**: Read agreement IDs from CSV file in the input directory
2. **Process**: For each agreement ID:
   - Call Time API to get UTC datetime
   - Call Generate API with the agreement ID to get the name
   - Build ProcessedRecord with Agreement, Time, and Name
3. **Write**:
   - Save the record to `agreement_records` table
   - Publish the record to Kafka topic `agreement-records`
4. **Error Handling**: If any step fails:
   - Log the error
   - Save to `bad_records` table
   - Continue processing next record

## Configuration Options

### Worker Thread Configuration
Modify in `application.yml`:
```yaml
batch:
  processing:
    chunk-size: 100              # Records per chunk
    thread-pool-size: 5          # Worker thread pool size
    concurrent-threads: 4        # Max concurrent threads
```

### Notification Configuration
```yaml
batch:
  notification:
    enabled: true
    email:
      enabled: false             # Set to true to enable email
      recipients: admin@example.com
    log:
      enabled: true              # Log-based notifications
```

## Customization

### Add Email Notifications
Update `NotificationService.java` to implement email sending logic using Spring Mail.

### Change Input Directory
Update `application.yml`:
```yaml
batch:
  input:
    directory: /path/to/your/input/directory
```

### Adjust API Timeouts
```yaml
api:
  timezone:
    connect-timeout: 5000        # milliseconds
    read-timeout: 10000
  generate:
    connect-timeout: 5000
    read-timeout: 10000
```

## Troubleshooting

### Issue: No CSV files found
- Check that the input directory exists and contains CSV files
- Verify the path in `application.yml`

### Issue: API connection errors
- Verify that both APIs are running and accessible
- Check network connectivity
- Review API timeout settings

### Issue: Database connection errors
- Verify PostgreSQL is running
- Check database credentials
- Ensure the `drum` schema exists

### Issue: Kafka publishing errors
- Verify Kafka is running on `localhost:9092`
- Check topic configuration
- Review Kafka producer settings

## Logs
Check application logs for detailed execution information:
```
[timestamp] - BATCH JOB STARTED: agreementProcessingJob (Execution ID: 1)
[timestamp] - Processing agreement ID: AGR001 from line: 1
[timestamp] - Sent message=[AGR001,2024-02-11T10:30:45Z,John Doe] with offset=[0]
[timestamp] - BATCH JOB COMPLETED: agreementProcessingJob
[timestamp] - Records Processed: 10
[timestamp] - Records Failed: 0
```
