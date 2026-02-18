## Batch Admin UI Integration Guide

This document describes how the Agreement Processor Batch integrates with the Batch Admin UI framework for configuration and monitoring.

---

## Overview

The batch application provides REST APIs for the Admin UI to:
1. **Configure email recipients** for notifications
2. **Configure worker threads** (when batch is not running)
3. **Monitor batch events** (started, completed, failed, stopped)
4. **Receive batch execution summaries** with statistics

---

## REST API Endpoints

### 1. Get Job Configuration

**GET** `/api/batch/config/{jobName}`

Retrieves the current configuration for a batch job.

**Response:**
```json
{
  "id": 1,
  "jobName": "agreementProcessingJob",
  "description": "Process agreement files with API integration and Kafka publishing",
  "enabled": true,
  "concurrentThreads": 4,
  "chunkSize": 100,
  "threadPoolSize": 5,
  "notificationEnabled": true,
  "emailEnabled": true,
  "emailRecipients": "admin@example.com,manager@example.com",
  "isRunning": false,
  "createdAt": "2024-02-11T10:00:00",
  "updatedAt": "2024-02-11T15:30:00"
}
```

---

### 2. Update Email Configuration

**PUT** `/api/batch/config/{jobName}/email`

Configures email notifications for the batch job. **Can be updated while job is running.**

**Request Body:**
```json
{
  "emailEnabled": true,
  "emailRecipients": "admin@example.com,manager@example.com,ops@example.com"
}
```

**Response:**
```json
{
  "message": "Email configuration updated successfully",
  "jobName": "agreementProcessingJob",
  "emailEnabled": true,
  "emailRecipients": "admin@example.com,manager@example.com,ops@example.com"
}
```

**Notes:**
- `emailRecipients` should be a comma-separated list of email addresses
- Email notifications will be sent for: job start, completion, failure, and stopped events
- Can be configured at any time, even while the batch is running

---

### 3. Update Worker Configuration

**PUT** `/api/batch/config/{jobName}/workers`

Configures parallel processing settings. **Can only be updated when batch is NOT running.**

**Request Body:**
```json
{
  "concurrentThreads": 8,
  "chunkSize": 200,
  "threadPoolSize": 10
}
```

**Response (Success):**
```json
{
  "message": "Configuration updated successfully",
  "jobName": "agreementProcessingJob",
  "configuration": {
    "id": 1,
    "jobName": "agreementProcessingJob",
    "concurrentThreads": 8,
    "chunkSize": 200,
    "threadPoolSize": 10,
    "isRunning": false
  }
}
```

**Response (Conflict - Job is Running):**
```json
{
  "error": "Cannot update configuration while job is running",
  "jobName": "agreementProcessingJob",
  "isRunning": true
}
```
**HTTP Status:** 409 Conflict

**Configuration Parameters:**
- `concurrentThreads`: Max number of threads processing chunks concurrently (default: 4)
- `chunkSize`: Number of records per chunk (default: 100)
- `threadPoolSize`: Worker thread pool size (default: 5)

**Important:**
- Worker configuration CANNOT be changed while the batch is running
- The API will return a 409 Conflict status if attempted during execution
- All parameters are optional - only provided values will be updated

---

### 4. Get Job Status

**GET** `/api/batch/config/{jobName}/status`

Retrieves the current running status and configuration.

**Response:**
```json
{
  "jobName": "agreementProcessingJob",
  "enabled": true,
  "isRunning": false,
  "concurrentThreads": 4,
  "chunkSize": 100,
  "threadPoolSize": 5
}
```

---

## Batch Events API

The batch application publishes events to the `batch_events` table for Admin UI monitoring.

### 5. Get All Events

**GET** `/api/batch/events`

Retrieves all batch events.

**Response:**
```json
[
  {
    "id": 1,
    "jobName": "agreementProcessingJob",
    "jobExecutionId": 123,
    "eventType": "STARTED",
    "status": "RUNNING",
    "recordsProcessed": null,
    "recordsFailed": null,
    "errorMessage": null,
    "startTime": "2024-02-11T10:00:00",
    "endTime": null,
    "durationMs": null,
    "createdAt": "2024-02-11T10:00:00"
  },
  {
    "id": 2,
    "jobName": "agreementProcessingJob",
    "jobExecutionId": 123,
    "eventType": "COMPLETED",
    "status": "COMPLETED",
    "recordsProcessed": 150,
    "recordsFailed": 5,
    "errorMessage": null,
    "startTime": "2024-02-11T10:00:00",
    "endTime": "2024-02-11T10:15:00",
    "durationMs": 900000,
    "createdAt": "2024-02-11T10:15:00"
  }
]
```

---

### 6. Get Events by Job Name

**GET** `/api/batch/events/job/{jobName}`

Retrieves events for a specific job.

**Example:** `/api/batch/events/job/agreementProcessingJob`

---

### 7. Get Events by Execution ID

**GET** `/api/batch/events/execution/{executionId}`

Retrieves events for a specific job execution.

**Example:** `/api/batch/events/execution/123`

---

### 8. Get Events by Type

**GET** `/api/batch/events/type/{eventType}`

Retrieves events of a specific type.

**Event Types:**
- `STARTED` - Job has started
- `COMPLETED` - Job completed successfully
- `FAILED` - Job failed with error
- `STOPPED` - Job was stopped manually or by system

**Example:** `/api/batch/events/type/FAILED`

---

### 9. Get Recent Events

**GET** `/api/batch/events/recent?hours=24`

Retrieves events from the last N hours (default: 24).

**Query Parameters:**
- `hours` (optional): Number of hours to look back (default: 24)

---

## Event Types and Payloads

### STARTED Event
Published when a batch job begins execution.

```json
{
  "jobName": "agreementProcessingJob",
  "jobExecutionId": 123,
  "eventType": "STARTED",
  "status": "RUNNING",
  "startTime": "2024-02-11T10:00:00"
}
```

---

### COMPLETED Event
Published when a batch job completes successfully.

```json
{
  "jobName": "agreementProcessingJob",
  "jobExecutionId": 123,
  "eventType": "COMPLETED",
  "status": "COMPLETED",
  "recordsProcessed": 150,
  "recordsFailed": 5,
  "startTime": "2024-02-11T10:00:00",
  "endTime": "2024-02-11T10:15:00",
  "durationMs": 900000
}
```

**Summary Information:**
- `recordsProcessed`: Number of successfully processed records
- `recordsFailed`: Number of failed records (saved to bad_records table)
- `durationMs`: Total execution time in milliseconds

---

### FAILED Event
Published when a batch job fails due to an error.

```json
{
  "jobName": "agreementProcessingJob",
  "jobExecutionId": 123,
  "eventType": "FAILED",
  "status": "FAILED",
  "errorMessage": "Database connection timeout",
  "startTime": "2024-02-11T10:00:00",
  "endTime": "2024-02-11T10:05:00",
  "durationMs": 300000
}
```

---

### STOPPED Event
Published when a batch job is stopped (manually or by system).

```json
{
  "jobName": "agreementProcessingJob",
  "jobExecutionId": 123,
  "eventType": "STOPPED",
  "status": "STOPPED",
  "errorMessage": "Job was stopped by user or system",
  "startTime": "2024-02-11T10:00:00",
  "endTime": "2024-02-11T10:03:00",
  "durationMs": 180000
}
```

---

## Email Notifications

When email is enabled via the Admin UI, the batch sends email notifications for:

### 1. Job Start Notification
**Subject:** `Batch Job Started: agreementProcessingJob`

**Body:**
```
Batch job has been started.

Job Name: agreementProcessingJob
Execution ID: 123
Started At: 2024-02-11T10:00:00
```

---

### 2. Job Completion Notification
**Subject:** `Batch Job Completed: agreementProcessingJob - COMPLETED`

**Body:**
```
Batch job has completed.

Job Name: agreementProcessingJob
Execution ID: 123
Status: COMPLETED
Records Processed: 150
Records Failed: 5
Completed At: 2024-02-11T10:15:00
```

---

### 3. Job Failure Notification
**Subject:** `Batch Job Failed: agreementProcessingJob`

**Body:**
```
Batch job has failed.

Job Name: agreementProcessingJob
Execution ID: 123
Error: Database connection timeout
Failed At: 2024-02-11T10:05:00
```

---

### 4. Job Stopped Notification
**Subject:** `Batch Job Stopped: agreementProcessingJob`

**Body:**
```
Batch job has been stopped.

Job Name: agreementProcessingJob
Execution ID: 123
Reason: Job was stopped by user or system
Stopped At: 2024-02-11T10:03:00
```

---

## Database Tables

### batch_job_registry
Stores job configuration managed by Admin UI.

```sql
CREATE TABLE drum.batch_job_registry (
    id BIGSERIAL PRIMARY KEY,
    job_name VARCHAR(255) UNIQUE NOT NULL,
    description TEXT,
    enabled BOOLEAN DEFAULT true,
    concurrent_threads INTEGER DEFAULT 4,
    chunk_size INTEGER DEFAULT 100,
    thread_pool_size INTEGER DEFAULT 5,
    notification_enabled BOOLEAN DEFAULT true,
    email_enabled BOOLEAN DEFAULT false,
    email_recipients TEXT,
    is_running BOOLEAN DEFAULT false,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

---

### batch_events
Stores batch execution events for Admin UI.

```sql
CREATE TABLE drum.batch_events (
    id BIGSERIAL PRIMARY KEY,
    job_name VARCHAR(255) NOT NULL,
    job_execution_id BIGINT,
    event_type VARCHAR(50) NOT NULL,
    status VARCHAR(50),
    records_processed BIGINT,
    records_failed BIGINT,
    error_message TEXT,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    duration_ms BIGINT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

---

## Admin UI Integration Flow

### 1. Configure Email Recipients
```
Admin UI → PUT /api/batch/config/agreementProcessingJob/email
{
  "emailEnabled": true,
  "emailRecipients": "admin@example.com,ops@example.com"
}
→ Batch updates batch_job_registry table
→ Future batch executions will send emails to these recipients
```

---

### 2. Configure Worker Threads (When Not Running)
```
Admin UI → GET /api/batch/config/agreementProcessingJob/status
← Returns: { "isRunning": false }

Admin UI → PUT /api/batch/config/agreementProcessingJob/workers
{
  "concurrentThreads": 8,
  "threadPoolSize": 10
}
→ Batch updates batch_job_registry table
→ Next batch execution will use new configuration
```

---

### 3. Monitor Batch Execution
```
Batch Job Starts
→ Publishes STARTED event to batch_events table
→ Sends email notification (if enabled)

Admin UI → GET /api/batch/events/recent?hours=1
← Returns recent events including STARTED event

Batch Job Completes
→ Publishes COMPLETED event with summary
→ Sends email notification with statistics

Admin UI → GET /api/batch/events/execution/123
← Returns [STARTED, COMPLETED] events
```

---

### 4. Handle Failures
```
Batch Job Fails
→ Publishes FAILED event with error message
→ Sends email notification with error details

Admin UI → GET /api/batch/events/type/FAILED
← Returns all failed events for monitoring
```

---

## Implementation Notes

### Email Configuration
- Email recipients are stored in `batch_job_registry.email_recipients` as a comma-separated list
- Can be updated at any time, even during batch execution
- Updates via Admin UI are immediately reflected in the next notification
- Email service logs notifications (actual sending requires JavaMailSender configuration)

### Worker Configuration
- Worker settings are read from `batch_job_registry` at batch startup
- Cannot be changed while batch is running (enforced by API)
- `isRunning` flag prevents configuration changes during execution
- Batch marks itself as running at start and not running at completion

### Event Publishing
- Events are published to `batch_events` table asynchronously
- Events are never deleted (retain for audit/monitoring)
- Admin UI can query events by job, execution, type, or time range
- Events include execution statistics (records processed, failed, duration)

---

## Example Admin UI Workflow

### Scenario: Configure and Monitor Agreement Processing

1. **Check if batch is running:**
   ```
   GET /api/batch/config/agreementProcessingJob/status
   ```

2. **Configure email recipients (can do anytime):**
   ```
   PUT /api/batch/config/agreementProcessingJob/email
   {
     "emailEnabled": true,
     "emailRecipients": "ops-team@example.com"
   }
   ```

3. **Configure workers (only when not running):**
   ```
   PUT /api/batch/config/agreementProcessingJob/workers
   {
     "concurrentThreads": 8,
     "chunkSize": 200,
     "threadPoolSize": 10
   }
   ```

4. **Start batch job** (via scheduler or manual trigger)

5. **Monitor in real-time:**
   ```
   GET /api/batch/events/recent?hours=1
   ```

6. **View execution summary after completion:**
   ```
   GET /api/batch/events/execution/123
   ```

---

## Error Handling

### Configuration Conflicts
- **409 Conflict**: Attempting to update worker config while batch is running
- **404 Not Found**: Job name doesn't exist in registry
- **500 Internal Server Error**: Database or system error

### Event Publishing Failures
- Event publishing failures are logged but don't stop batch execution
- Failed event publishes are retried (if applicable)
- Batch continues even if event publishing fails

---

## Security Considerations

### API Security
- Implement authentication/authorization for Admin UI endpoints
- Validate email addresses before storing
- Sanitize input to prevent SQL injection
- Use HTTPS for all API communication

### Email Security
- Validate email recipient format
- Implement rate limiting for notifications
- Configure SMTP authentication
- Use TLS for email transmission

---

## Testing

### Test Email Configuration
```bash
curl -X PUT http://localhost:8080/api/batch/config/agreementProcessingJob/email \
  -H "Content-Type: application/json" \
  -d '{
    "emailEnabled": true,
    "emailRecipients": "test@example.com"
  }'
```

### Test Worker Configuration
```bash
# First check if running
curl http://localhost:8080/api/batch/config/agreementProcessingJob/status

# Update if not running
curl -X PUT http://localhost:8080/api/batch/config/agreementProcessingJob/workers \
  -H "Content-Type: application/json" \
  -d '{
    "concurrentThreads": 6,
    "chunkSize": 150,
    "threadPoolSize": 8
  }'
```

### Monitor Events
```bash
# Get recent events
curl http://localhost:8080/api/batch/events/recent?hours=24

# Get events by job
curl http://localhost:8080/api/batch/events/job/agreementProcessingJob

# Get failed events only
curl http://localhost:8080/api/batch/events/type/FAILED
```

---

## Summary

The batch application is fully integrated with the Admin UI framework:

✅ **Email Configuration** - Configure recipients from UI at any time
✅ **Worker Configuration** - Configure threads from UI when batch is not running
✅ **Event Publishing** - All batch events (start, complete, fail, stop) published to database
✅ **Execution Summaries** - Statistics (records processed/failed, duration) included in events
✅ **Email Notifications** - Sent for all batch lifecycle events when enabled
✅ **REST APIs** - Full API for configuration and monitoring
✅ **Database Tables** - All data stored in PostgreSQL for Admin UI access

The batch application does NOT configure workers programmatically - all configuration is managed through the database and Admin UI.
