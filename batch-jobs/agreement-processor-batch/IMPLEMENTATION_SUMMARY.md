# Agreement Processor Batch - Implementation Summary

## Overview
A complete Spring Batch application has been created that processes agreement files from an input directory, enriches them with data from two external APIs, stores results in PostgreSQL, and publishes records to Kafka.

## Features Implemented

### ✅ 1. File Processing from Input Directory
- **Location**: `./input` directory (configurable)
- **Format**: CSV files with one agreement ID per line
- **Sample File**: `input/sample-agreements.csv` provided
- **Reader**: Custom `FlatFileItemReader` that reads agreement IDs line by line

### ✅ 2. Database Integration
**Connection String**:
```
jdbc:postgresql://localhost:5432/appdb?user=admin&password=admin123&currentSchema=drum
```

**Tables Created**:
1. **agreement_records** - Stores successfully processed records
   - Columns: `agreement`, `time`, `name`
   - Auto-generated ID and timestamps

2. **bad_records** - Stores failed records
   - Captures raw data, error message, and error type
   - Tracks which job execution failed

3. **batch_job_registry** - Job registration and configuration
   - Stores job metadata and settings
   - Configurable worker threads and chunk size

### ✅ 3. API Integration

#### Time API
- **Endpoint**: `https://time.now/developer/api/timezone/Europe/London`
- **Field Used**: `utc_datetime`
- **Action**: Fetches current UTC time and adds to record

#### Generate API
- **Endpoint**: `http://localhost:7070/api/generate/{ID}`
- **Field Used**: `name`
- **Action**: Gets name for each agreement ID and adds to record

### ✅ 4. Kafka Publishing
- **Bootstrap Servers**: `localhost:9092` (from application.properties)
- **Topic**: `agreement-records`
- **Format**: CSV - "Agreement,Time,Name"
- **Example**: `AGR001,2024-02-11T10:30:45Z,John Doe`
- **Producer Config**:
  - Acks: all
  - Retries: 3
  - Reliable delivery with confirmation

### ✅ 5. Error Handling & Bad Record Tracking
- **Fault Tolerance**: Skip policy for all exceptions
- **Bad Record Storage**: Failed records saved to `bad_records` table
- **Error Types**:
  - `READ_ERROR` - File reading issues
  - `PROCESS_ERROR` - API call failures
  - `WRITE_ERROR` - Database/Kafka write failures
- **Skip Listener**: `AgreementSkipListener` captures all errors
- **Continuation**: Batch continues processing even if some records fail

### ✅ 6. Batch Registration
- **Auto-Registration**: Jobs register themselves on first run
- **Registry Table**: `batch_job_registry` stores job configuration
- **Service**: `BatchRegistryService` manages registration
- **Features**:
  - Job enable/disable flag
  - Configurable concurrent threads
  - Configurable chunk size
  - Notification preferences

### ✅ 7. Parallel Processing Configuration
- **Thread Pool Size**: 5 workers (configurable)
- **Concurrent Threads**: 4 (configurable via throttle limit)
- **Chunk Size**: 100 records per chunk (configurable)
- **Task Executor**: `ThreadPoolTaskExecutor` for parallel processing
- **Configuration Location**: `application.yml`
```yaml
batch:
  processing:
    chunk-size: 100
    thread-pool-size: 5
    concurrent-threads: 4
```

### ✅ 8. Batch Notifications
- **Service**: `NotificationService`
- **Notification Types**:
  1. Job Start - Logs job name and execution ID
  2. Job Completion - Logs status, records processed, and records failed
  3. Job Failure - Logs error message and details
- **Channels**:
  - ✅ Log-based notifications (enabled)
  - Email notifications (framework ready, can be configured)
- **Listener**: `AgreementJobExecutionListener` triggers notifications

## Project Structure

```
batch-jobs/agreement-processor-batch/
├── pom.xml
├── README.md
├── SETUP.md
├── IMPLEMENTATION_SUMMARY.md
├── input/
│   └── sample-agreements.csv
├── src/
│   ├── main/
│   │   ├── java/com/bank/batch/agreement/
│   │   │   ├── AgreementProcessorBatchApplication.java
│   │   │   ├── entity/
│   │   │   │   ├── AgreementRecord.java
│   │   │   │   ├── BadRecord.java
│   │   │   │   └── BatchJobRegistry.java
│   │   │   ├── repository/
│   │   │   │   ├── AgreementRecordRepository.java
│   │   │   │   ├── BadRecordRepository.java
│   │   │   │   └── BatchJobRegistryRepository.java
│   │   │   ├── dto/
│   │   │   │   ├── AgreementInputRecord.java
│   │   │   │   ├── ProcessedRecord.java
│   │   │   │   ├── TimeApiResponse.java
│   │   │   │   └── GenerateApiResponse.java
│   │   │   ├── client/
│   │   │   │   ├── TimeApiClient.java
│   │   │   │   └── GenerateApiClient.java
│   │   │   ├── processor/
│   │   │   │   └── AgreementItemProcessor.java
│   │   │   ├── service/
│   │   │   │   ├── KafkaProducerService.java
│   │   │   │   ├── BadRecordService.java
│   │   │   │   ├── NotificationService.java
│   │   │   │   └── BatchRegistryService.java
│   │   │   ├── listener/
│   │   │   │   ├── AgreementJobExecutionListener.java
│   │   │   │   └── AgreementSkipListener.java
│   │   │   └── config/
│   │   │       ├── AgreementBatchConfig.java
│   │   │       ├── KafkaProducerConfig.java
│   │   │       └── RestTemplateConfig.java
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application.properties.template
│   │       └── schema.sql
│   └── test/
│       ├── java/com/bank/batch/agreement/
│       │   └── AgreementProcessorBatchApplicationTest.java
│       └── resources/
│           └── application-test.yml
```

## Processing Flow

```
1. READ
   ↓
   Read agreement IDs from CSV file in input directory
   ↓
2. PROCESS (for each agreement ID)
   ↓
   Call Time API → Get UTC datetime
   ↓
   Call Generate API → Get name
   ↓
   Build ProcessedRecord(agreement, time, name)
   ↓
3. WRITE
   ↓
   Save to agreement_records table
   ↓
   Publish to Kafka topic "agreement-records"
   ↓
4. ERROR HANDLING
   ↓
   If any step fails → Save to bad_records table
   ↓
   Continue processing next record
```

## Configuration Files

### application.yml
- Database connection (PostgreSQL)
- Kafka configuration
- Batch processing settings
- API endpoints
- Thread pool configuration
- Notification settings

### application.properties.template
- Template for production configuration
- All configurable properties documented

### schema.sql
- Database schema creation script
- Tables: agreement_records, bad_records, batch_job_registry
- Indexes for performance
- Comments for documentation

## Key Components

### ItemReader
- **Class**: Custom implementation in `AgreementBatchConfig`
- **Function**: Reads CSV files from input directory
- **Output**: `AgreementInputRecord` (ID + line number)

### ItemProcessor
- **Class**: `AgreementItemProcessor`
- **Function**:
  1. Calls Time API
  2. Calls Generate API
  3. Builds ProcessedRecord
- **Error Handling**: Throws exception to trigger skip

### ItemWriter
- **Class**: Custom implementation in `AgreementBatchConfig`
- **Function**:
  1. Saves to database via `AgreementRecordRepository`
  2. Publishes to Kafka via `KafkaProducerService`

### Listeners
1. **AgreementJobExecutionListener**
   - Registers job before execution
   - Sends notifications before/after job
   - Collects statistics

2. **AgreementSkipListener**
   - Captures skipped records
   - Saves to bad_records table
   - Logs error details

## How to Run

### Prerequisites
1. PostgreSQL running on localhost:5432
2. Kafka running on localhost:9092
3. Generate API running on localhost:7070
4. Input CSV file in `./input` directory

### Build
```bash
cd batch-platform
mvn clean install
```

### Run
```bash
cd batch-jobs/agreement-processor-batch
mvn spring-boot:run
```

Or:
```bash
java -jar target/agreement-processor-batch-1.0.0-SNAPSHOT.jar
```

## Testing

### Unit Tests
- Application context test included
- Uses H2 in-memory database
- Test profile configuration provided

### Integration Testing
1. Place test file in `input/` directory
2. Start all dependencies
3. Run the application
4. Check database tables
5. Monitor Kafka topic

## Monitoring

### Database Queries
```sql
-- Successful records
SELECT * FROM drum.agreement_records;

-- Failed records
SELECT * FROM drum.bad_records;

-- Job execution status
SELECT * FROM drum.batch_job_execution;
```

### Kafka Consumer
```bash
kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic agreement-records --from-beginning
```

### Logs
Application logs show detailed execution:
- Job start/completion
- Record processing
- API calls
- Kafka publishing
- Errors and skips

## Customization Points

1. **Chunk Size**: Adjust in `application.yml`
2. **Thread Pool**: Configure worker threads
3. **API Timeouts**: Set connection and read timeouts
4. **Input Directory**: Change file source location
5. **Kafka Topic**: Modify topic name
6. **Notifications**: Enable email, customize messages

## Production Considerations

1. **Externalize Credentials**: Use environment variables
2. **Enable SSL**: For Kafka and database
3. **Add Monitoring**: Actuator endpoints
4. **Schedule Jobs**: Cron or Spring Scheduler
5. **Archive Files**: Move processed files
6. **Retention Policy**: Clean old batch metadata
7. **Alerting**: Integrate with monitoring tools

## Documentation Provided

1. **README.md** - Comprehensive feature documentation
2. **SETUP.md** - Step-by-step setup and deployment guide
3. **IMPLEMENTATION_SUMMARY.md** - This file, technical overview
4. **schema.sql** - Database schema with comments
5. **application.properties.template** - Configuration template

## All Requirements Met ✅

- ✅ File reading from input directory
- ✅ Database storage with connection string
- ✅ Time API integration with utc_datetime field
- ✅ Generate API integration with name field
- ✅ Kafka publishing with comma-separated format
- ✅ Three-column table (Agreement, Time, Name)
- ✅ Bad record handling and storage
- ✅ Batch registration system
- ✅ Configurable parallel processing workers
- ✅ Batch notifications

## Next Steps

1. Set up the database schema
2. Configure application.properties
3. Start Kafka and PostgreSQL
4. Deploy or mock the Generate API
5. Place input files in the input directory
6. Run the batch application
7. Monitor logs and database
8. Check Kafka topic for published records
