# Agreement Processor Batch - Quick Reference

## Quick Start

```bash
# Build
cd batch-platform && mvn clean install

# Run
cd batch-jobs/agreement-processor-batch
./run.sh
```

---

## Admin UI REST APIs

### Configure Email (Can do anytime)
```bash
curl -X PUT http://localhost:8080/api/batch/config/agreementProcessingJob/email \
  -H "Content-Type: application/json" \
  -d '{
    "emailEnabled": true,
    "emailRecipients": "admin@example.com,ops@example.com"
  }'
```

### Configure Workers (Only when NOT running)
```bash
# Check if running first
curl http://localhost:8080/api/batch/config/agreementProcessingJob/status

# Update if not running
curl -X PUT http://localhost:8080/api/batch/config/agreementProcessingJob/workers \
  -H "Content-Type: application/json" \
  -d '{
    "concurrentThreads": 8,
    "chunkSize": 200,
    "threadPoolSize": 10
  }'
```

### Monitor Batch Events
```bash
# Recent events
curl http://localhost:8080/api/batch/events/recent?hours=24

# Failed events
curl http://localhost:8080/api/batch/events/type/FAILED

# Specific job events
curl http://localhost:8080/api/batch/events/job/agreementProcessingJob
```

---

## Database Queries

```sql
-- View successful records
SELECT * FROM drum.agreement_records ORDER BY created_at DESC LIMIT 10;

-- View failed records
SELECT * FROM drum.bad_records ORDER BY created_at DESC LIMIT 10;

-- View batch configuration
SELECT * FROM drum.batch_job_registry;

-- View batch events
SELECT * FROM drum.batch_events ORDER BY created_at DESC LIMIT 10;

-- Get batch execution summary
SELECT
    event_type,
    status,
    records_processed,
    records_failed,
    duration_ms,
    created_at
FROM drum.batch_events
WHERE job_execution_id = 123;
```

---

## Kafka Consumer

```bash
kafka-console-consumer \
  --bootstrap-server localhost:9092 \
  --topic agreement-records \
  --from-beginning
```

---

## Input File Format

Create CSV in `./input/` directory:
```
AGR001
AGR002
AGR003
```

---

## Event Types

| Event | When | Includes |
|-------|------|----------|
| STARTED | Batch begins | Start time |
| COMPLETED | Batch finishes | Records processed/failed, duration |
| FAILED | Batch errors | Error message, duration |
| STOPPED | Batch stopped | Reason, duration |

---

## Configuration Parameters

| Parameter | Default | Description |
|-----------|---------|-------------|
| concurrentThreads | 4 | Max concurrent threads |
| chunkSize | 100 | Records per chunk |
| threadPoolSize | 5 | Worker thread pool size |
| emailEnabled | false | Send email notifications |
| emailRecipients | "" | Comma-separated emails |

---

## Documentation Files

| File | Purpose |
|------|---------|
| `README.md` | Complete feature documentation |
| `SETUP.md` | Setup and deployment guide |
| `ARCHITECTURE.md` | Architecture diagrams |
| `ADMIN_UI_INTEGRATION.md` | Admin UI API documentation |
| `ADMIN_UI_FEATURES.md` | Admin UI feature summary |
| `IMPLEMENTATION_SUMMARY.md` | Technical implementation |
| `QUICK_REFERENCE.md` | This file |

---

## Common Tasks

### View Job Status
```bash
curl http://localhost:8080/api/batch/config/agreementProcessingJob/status
```

### Get Job Configuration
```bash
curl http://localhost:8080/api/batch/config/agreementProcessingJob
```

### Check Recent Failures
```bash
curl http://localhost:8080/api/batch/events/type/FAILED
```

### View Last Execution
```sql
SELECT * FROM drum.batch_events
WHERE job_name = 'agreementProcessingJob'
ORDER BY created_at DESC LIMIT 2;
```
