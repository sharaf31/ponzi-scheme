# Agreement Processor Batch - Architecture

## System Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────┐
│                     Agreement Processor Batch Application                │
└─────────────────────────────────────────────────────────────────────────┘

INPUT
┌──────────────────┐
│  Input Directory │
│   ./input/       │
│                  │
│  *.csv files     │
│  AGR001          │
│  AGR002          │
│  AGR003          │
│  ...             │
└────────┬─────────┘
         │
         ▼
┌─────────────────────────────────────────────────────────────────────┐
│                          SPRING BATCH JOB                            │
│                     (agreementProcessingJob)                         │
├─────────────────────────────────────────────────────────────────────┤
│                                                                       │
│  ┌─────────────────────────────────────────────────────────────┐   │
│  │                    STEP: agreementProcessingStep             │   │
│  │                                                               │   │
│  │  ┌───────────────┐    ┌──────────────┐    ┌──────────────┐ │   │
│  │  │  ITEM READER  │───▶│    ITEM      │───▶│ ITEM WRITER  │ │   │
│  │  │               │    │  PROCESSOR   │    │              │ │   │
│  │  │ FlatFileItem  │    │              │    │  Database +  │ │   │
│  │  │    Reader     │    │ API Clients  │    │    Kafka     │ │   │
│  │  └───────────────┘    └──────────────┘    └──────────────┘ │   │
│  │                                                               │   │
│  │  Chunk Size: 100 records                                     │   │
│  │  Thread Pool: 5 workers                                      │   │
│  │  Concurrent Threads: 4                                       │   │
│  └─────────────────────────────────────────────────────────────┘   │
│                                                                       │
│  ┌─────────────────────────────────────────────────────────────┐   │
│  │                    ERROR HANDLING                            │   │
│  │                                                               │   │
│  │  ┌──────────────────┐                                        │   │
│  │  │  Skip Listener   │──▶ Bad Records Table                  │   │
│  │  └──────────────────┘                                        │   │
│  │                                                               │   │
│  │  Skip Policy: Skip all exceptions                            │   │
│  │  Continue processing on errors                               │   │
│  └─────────────────────────────────────────────────────────────┘   │
│                                                                       │
│  ┌─────────────────────────────────────────────────────────────┐   │
│  │              JOB EXECUTION LISTENER                          │   │
│  │                                                               │   │
│  │  • Register job                                              │   │
│  │  • Send start notification                                   │   │
│  │  • Send completion notification                              │   │
│  │  • Collect statistics                                        │   │
│  └─────────────────────────────────────────────────────────────┘   │
│                                                                       │
└─────────────────────────────────────────────────────────────────────┘


PROCESSING FLOW (for each record)
┌──────────────┐
│ Read Record  │  Input: AGR001
│ (from CSV)   │
└──────┬───────┘
       │
       ▼
┌──────────────────────────────────────────────────────────┐
│              ITEM PROCESSOR                               │
│                                                            │
│  1. Call Time API                                         │
│     ┌────────────────────────────────────────────┐       │
│     │ GET https://time.now/.../Europe/London     │       │
│     │ Response: { "utc_datetime": "2024-..." }   │       │
│     └────────────────────────────────────────────┘       │
│                    │                                       │
│                    ▼                                       │
│  2. Call Generate API                                     │
│     ┌────────────────────────────────────────────┐       │
│     │ GET http://localhost:7070/api/generate/AGR001      │
│     │ Response: { "name": "John Doe" }           │       │
│     └────────────────────────────────────────────┘       │
│                    │                                       │
│                    ▼                                       │
│  3. Build ProcessedRecord                                 │
│     ┌────────────────────────────────────────────┐       │
│     │ agreement: "AGR001"                        │       │
│     │ time: "2024-02-11T10:30:45Z"              │       │
│     │ name: "John Doe"                           │       │
│     └────────────────────────────────────────────┘       │
│                                                            │
└──────────────────────┬─────────────────────────────────────┘
                       │
                       ▼
┌──────────────────────────────────────────────────────────┐
│              ITEM WRITER                                  │
│                                                            │
│  1. Save to Database                                      │
│     ┌────────────────────────────────────────────┐       │
│     │ INSERT INTO agreement_records              │       │
│     │   (agreement, time, name)                  │       │
│     │ VALUES ('AGR001', '2024-...', 'John Doe')  │       │
│     └────────────────────────────────────────────┘       │
│                    │                                       │
│                    ▼                                       │
│  2. Publish to Kafka                                      │
│     ┌────────────────────────────────────────────┐       │
│     │ Topic: agreement-records                   │       │
│     │ Message: "AGR001,2024-...,John Doe"        │       │
│     └────────────────────────────────────────────┘       │
│                                                            │
└────────────────────────────────────────────────────────────┘


ERROR HANDLING FLOW
┌────────────────┐
│ Exception      │  API failure, network error, etc.
│ Occurred       │
└────────┬───────┘
         │
         ▼
┌─────────────────────────────────────────┐
│      Skip Listener Activated             │
│                                           │
│  • Capture exception details             │
│  • Get job execution ID                  │
│  • Determine error type:                 │
│    - READ_ERROR                          │
│    - PROCESS_ERROR                       │
│    - WRITE_ERROR                         │
│                                           │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  Save to bad_records Table               │
│                                           │
│  ┌────────────────────────────────────┐ │
│  │ raw_data: "AGR001"                 │ │
│  │ error_message: "Connection timeout"│ │
│  │ error_type: "PROCESS_ERROR"        │ │
│  │ job_execution_id: 123              │ │
│  └────────────────────────────────────┘ │
│                                           │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  Log Error and Continue                  │
│  Process next record                     │
└─────────────────────────────────────────┘


EXTERNAL SYSTEMS
┌──────────────────────────────────────────────────────────────────┐
│                                                                    │
│  ┌─────────────────────┐                                         │
│  │   PostgreSQL DB      │                                         │
│  │   localhost:5432     │                                         │
│  │   Database: appdb    │                                         │
│  │   Schema: drum       │                                         │
│  │                      │                                         │
│  │  Tables:             │                                         │
│  │  • agreement_records │  ◀── Successful records                │
│  │  • bad_records       │  ◀── Failed records                    │
│  │  • batch_job_registry│  ◀── Job configuration                 │
│  │  • BATCH_* tables    │  ◀── Spring Batch metadata             │
│  └─────────────────────┘                                         │
│                                                                    │
│  ┌─────────────────────┐                                         │
│  │   Kafka Broker       │                                         │
│  │   localhost:9092     │                                         │
│  │                      │                                         │
│  │  Topic:              │                                         │
│  │  • agreement-records │  ◀── Published records (CSV format)    │
│  │                      │                                         │
│  └─────────────────────┘                                         │
│                                                                    │
│  ┌─────────────────────────────────────┐                         │
│  │   Time API                           │                         │
│  │   https://time.now/.../Europe/London │                         │
│  │                                       │                         │
│  │   Response:                           │                         │
│  │   {                                   │                         │
│  │     "utc_datetime": "2024-02-11..."  │  ◀── UTC timestamp     │
│  │     "timezone": "Europe/London",      │                         │
│  │     ...                               │                         │
│  │   }                                   │                         │
│  └─────────────────────────────────────┘                         │
│                                                                    │
│  ┌─────────────────────────────────────┐                         │
│  │   Generate API                       │                         │
│  │   http://localhost:7070/api/generate │                         │
│  │                                       │                         │
│  │   Response:                           │                         │
│  │   {                                   │                         │
│  │     "id": "AGR001",                   │                         │
│  │     "name": "John Doe"               │  ◀── Generated name     │
│  │   }                                   │                         │
│  └─────────────────────────────────────┘                         │
│                                                                    │
└──────────────────────────────────────────────────────────────────┘


PARALLEL PROCESSING
┌─────────────────────────────────────────────────────────────┐
│                  Thread Pool (5 workers)                     │
│                                                               │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌──────────┐   │
│  │ Worker 1 │  │ Worker 2 │  │ Worker 3 │  │ Worker 4 │ ...│
│  │          │  │          │  │          │  │          │   │
│  │ Chunk 1  │  │ Chunk 2  │  │ Chunk 3  │  │ Chunk 4  │   │
│  │ (100 rec)│  │ (100 rec)│  │ (100 rec)│  │ (100 rec)│   │
│  └──────────┘  └──────────┘  └──────────┘  └──────────┘   │
│                                                               │
│  Throttle Limit: 4 concurrent threads                        │
│  Chunk Size: 100 records per chunk                           │
│                                                               │
└─────────────────────────────────────────────────────────────┘


NOTIFICATION FLOW
┌──────────────────────────────────────────────────────────────┐
│                    Job Lifecycle Events                       │
│                                                               │
│  1. Before Job                                               │
│     ├─▶ Register job in registry table                      │
│     ├─▶ Check if job is enabled                             │
│     └─▶ Send start notification                             │
│                                                               │
│  2. During Job                                               │
│     ├─▶ Process records                                     │
│     ├─▶ Log progress                                        │
│     └─▶ Handle errors                                       │
│                                                               │
│  3. After Job                                                │
│     ├─▶ Count successful records                            │
│     ├─▶ Count failed records                                │
│     ├─▶ Determine job status (COMPLETED/FAILED)             │
│     └─▶ Send completion/failure notification                │
│                                                               │
│  Notification Channels:                                      │
│  • Log (enabled by default)                                 │
│  • Email (configurable)                                     │
│                                                               │
└──────────────────────────────────────────────────────────────┘


DATA FLOW EXAMPLE
┌──────────────────────────────────────────────────────────────┐
│                                                               │
│  Input File (sample-agreements.csv)                          │
│  ┌─────────┐                                                 │
│  │ AGR001  │                                                 │
│  │ AGR002  │                                                 │
│  │ AGR003  │                                                 │
│  └─────────┘                                                 │
│      │                                                        │
│      ▼                                                        │
│  Processing                                                   │
│  ┌──────────────────────────────────────────────────────┐   │
│  │ AGR001 + Time API + Generate API                      │   │
│  │   ↓                                                    │   │
│  │ AGR001,2024-02-11T10:30:45Z,John Doe                  │   │
│  └──────────────────────────────────────────────────────┘   │
│      │                                                        │
│      ├─▶ Database: agreement_records table                  │
│      │   ┌──────────────────────────────────────────────┐   │
│      │   │ id | agreement | time | name                 │   │
│      │   │ 1  | AGR001    | ...  | John Doe             │   │
│      │   └──────────────────────────────────────────────┘   │
│      │                                                        │
│      └─▶ Kafka: agreement-records topic                     │
│          ┌──────────────────────────────────────────────┐   │
│          │ AGR001,2024-02-11T10:30:45Z,John Doe         │   │
│          └──────────────────────────────────────────────┘   │
│                                                               │
└──────────────────────────────────────────────────────────────┘


COMPONENT DIAGRAM
┌──────────────────────────────────────────────────────────────┐
│                   Spring Boot Application                     │
│                                                               │
│  ┌────────────────────────────────────────────────────────┐ │
│  │                    Configuration Layer                  │ │
│  │                                                          │ │
│  │  • AgreementBatchConfig                                 │ │
│  │  • KafkaProducerConfig                                  │ │
│  │  • RestTemplateConfig                                   │ │
│  └────────────────────────────────────────────────────────┘ │
│                                                               │
│  ┌────────────────────────────────────────────────────────┐ │
│  │                      Service Layer                      │ │
│  │                                                          │ │
│  │  • KafkaProducerService                                 │ │
│  │  • BadRecordService                                     │ │
│  │  • NotificationService                                  │ │
│  │  • BatchRegistryService                                 │ │
│  └────────────────────────────────────────────────────────┘ │
│                                                               │
│  ┌────────────────────────────────────────────────────────┐ │
│  │                      Client Layer                       │ │
│  │                                                          │ │
│  │  • TimeApiClient                                        │ │
│  │  • GenerateApiClient                                    │ │
│  └────────────────────────────────────────────────────────┘ │
│                                                               │
│  ┌────────────────────────────────────────────────────────┐ │
│  │                   Processor Layer                       │ │
│  │                                                          │ │
│  │  • AgreementItemProcessor                               │ │
│  └────────────────────────────────────────────────────────┘ │
│                                                               │
│  ┌────────────────────────────────────────────────────────┐ │
│  │                   Listener Layer                        │ │
│  │                                                          │ │
│  │  • AgreementJobExecutionListener                        │ │
│  │  • AgreementSkipListener                                │ │
│  └────────────────────────────────────────────────────────┘ │
│                                                               │
│  ┌────────────────────────────────────────────────────────┐ │
│  │                  Repository Layer                       │ │
│  │                                                          │ │
│  │  • AgreementRecordRepository                            │ │
│  │  • BadRecordRepository                                  │ │
│  │  • BatchJobRegistryRepository                           │ │
│  └────────────────────────────────────────────────────────┘ │
│                                                               │
│  ┌────────────────────────────────────────────────────────┐ │
│  │                     Entity Layer                        │ │
│  │                                                          │ │
│  │  • AgreementRecord                                      │ │
│  │  • BadRecord                                            │ │
│  │  • BatchJobRegistry                                     │ │
│  └────────────────────────────────────────────────────────┘ │
│                                                               │
└──────────────────────────────────────────────────────────────┘
```

## Key Design Decisions

### 1. Chunk-Oriented Processing
- **Why**: Efficient memory usage and transaction management
- **Benefit**: Process large files without loading everything into memory
- **Configuration**: 100 records per chunk (configurable)

### 2. Parallel Processing
- **Why**: Faster processing of large datasets
- **Implementation**: ThreadPoolTaskExecutor with throttle limit
- **Configuration**: 5 workers, 4 concurrent threads

### 3. Fault Tolerance
- **Why**: Batch should not fail completely due to individual record errors
- **Implementation**: Skip policy with custom listener
- **Result**: Bad records tracked, job continues

### 4. Separation of Concerns
- **Clients**: Handle API communication
- **Services**: Handle business logic
- **Processors**: Handle record transformation
- **Listeners**: Handle cross-cutting concerns (notifications, error tracking)

### 5. Database Schema Isolation
- **Why**: Avoid conflicts with other applications
- **Implementation**: All tables in `drum` schema
- **Benefit**: Clean separation and easy management

### 6. Kafka Reliability
- **Why**: Ensure messages are delivered
- **Configuration**: acks=all, retries=3
- **Benefit**: No message loss

### 7. Extensibility
- **Configuration**: Externalized in application.yml
- **Notifications**: Pluggable (log, email)
- **Job Registry**: Dynamic job configuration

## Performance Characteristics

### Throughput
- **Single-threaded**: ~100-200 records/minute (depends on API latency)
- **Multi-threaded (4 workers)**: ~400-800 records/minute
- **Bottleneck**: External API response time

### Scalability
- **Vertical**: Increase thread pool size and concurrent threads
- **Horizontal**: Run multiple instances with different input directories

### Resource Usage
- **Memory**: Low (chunk-based processing)
- **Database Connections**: Pooled (max 10 by default)
- **Network**: Moderate (API calls for each record)

## Security Considerations

1. **Database Credentials**: Should be externalized in production
2. **API Authentication**: Add if required by APIs
3. **Kafka SSL**: Enable for production
4. **Network Security**: Use VPN/firewall for API access
5. **Data Encryption**: Enable in-transit and at-rest encryption
