# Configuration Behavior Notes

## Worker Configuration from Admin UI

### How It Works

When you update worker configuration via the Admin UI:

```bash
PUT /api/batch/config/agreementProcessingJob/workers
{
  "concurrentThreads": 8,
  "chunkSize": 200,
  "threadPoolSize": 10
}
```

The settings are **saved to the database** (`batch_job_registry` table) but:

### ⚠️ Important: Configuration Takes Effect on Next Batch Run

**Current behavior:**
- Configuration updates are saved to the database immediately
- The new configuration is **read at batch startup**
- Changes will apply to the **next batch execution**
- Currently running batch continues with old settings

**Why:**
- Spring Beans (`TaskExecutor`, `Step`) are created once at application startup
- The batch application reads configuration from the database when it starts
- This is the standard Spring Batch behavior

### Configuration Flow

```
1. Admin UI → PUT /api/batch/config/agreementProcessingJob/workers
   └─▶ Saves to database (batch_job_registry)

2. Current Batch Execution (if running)
   └─▶ Continues with existing configuration
   └─▶ Cannot be changed mid-execution (enforced by 409 Conflict response)

3. Next Batch Execution
   └─▶ Reads new configuration from database
   └─▶ Creates TaskExecutor with new threadPoolSize
   └─▶ Creates Step with new chunkSize
   └─▶ Uses new settings
```

---

## Current Implementation

### Default Configuration (application.yml)

Used only for **initial registration** if job is not in database:

```yaml
batch:
  processing:
    chunk-size: 100
    thread-pool-size: 5
    concurrent-threads: 4
```

### Runtime Configuration (from database)

After first run, configuration comes from `batch_job_registry` table:

```sql
SELECT
    chunk_size,
    thread_pool_size,
    concurrent_threads,
    is_running
FROM drum.batch_job_registry
WHERE job_name = 'agreementProcessingJob';
```

---

## Future Enhancement Options

If you need configuration changes to apply **immediately** (hot reload), consider:

### Option 1: Job Restart API
```java
// Add endpoint to stop and restart with new config
POST /api/batch/config/{jobName}/restart
```

### Option 2: Dynamic Bean Refresh
```java
// Use prototype-scoped beans that are recreated for each job run
@Scope("prototype")
@Bean
public TaskExecutor taskExecutor() { ... }
```

### Option 3: Job Parameters
```java
// Pass configuration as job parameters
JobParameters params = new JobParametersBuilder()
    .addLong("threadPoolSize", config.getThreadPoolSize())
    .addLong("chunkSize", config.getChunkSize())
    .toJobParameters();
```

**Current implementation uses Option 3 implicitly** - configuration is read from database at job start via `BatchRegistryService`.

---

## Best Practices

### 1. Update Configuration When Batch is Not Running
```bash
# Check if running
GET /api/batch/config/agreementProcessingJob/status
Response: { "isRunning": false }

# Update configuration
PUT /api/batch/config/agreementProcessingJob/workers
{ "threadPoolSize": 10 }

# Start next batch execution
# New configuration will be used
```

### 2. Email Configuration Can Be Updated Anytime
```bash
# Email settings take effect immediately for next notification
PUT /api/batch/config/agreementProcessingJob/email
{
  "emailEnabled": true,
  "emailRecipients": "new-email@example.com"
}

# If batch is running, next notification uses new email
```

### 3. Plan Configuration Changes
- Update configuration during off-hours
- Schedule batch runs after configuration changes
- Monitor first run with new configuration
- Verify performance with new settings

---

## Testing Configuration Changes

### Test Scenario: Increase Thread Pool Size

```bash
# 1. Check current configuration
curl http://localhost:8080/api/batch/config/agreementProcessingJob

# 2. Ensure batch is not running
curl http://localhost:8080/api/batch/config/agreementProcessingJob/status

# 3. Update configuration
curl -X PUT http://localhost:8080/api/batch/config/agreementProcessingJob/workers \
  -H "Content-Type: application/json" \
  -d '{"threadPoolSize": 10, "chunkSize": 200}'

# 4. Run batch (manually or via scheduler)
# Configuration from database will be used

# 5. Monitor execution
curl http://localhost:8080/api/batch/events/recent?hours=1

# 6. Check performance and adjust if needed
```

---

## Configuration Priority

1. **Database** (`batch_job_registry`) - **Runtime configuration** (highest priority)
2. **Application Properties** (`application.yml`) - Initial defaults only

### Example:

**First Run:**
```
application.yml → threadPoolSize: 5
→ Job registered with threadPoolSize: 5
→ Saved to database
```

**Admin UI Update:**
```
PUT /workers → threadPoolSize: 10
→ Database updated: threadPoolSize: 10
```

**Next Run:**
```
Database → threadPoolSize: 10 (used)
application.yml → threadPoolSize: 5 (ignored)
```

---

## Summary

| Setting | Can Update While Running? | Takes Effect |
|---------|---------------------------|--------------|
| Email Recipients | ✅ Yes | Immediately (next notification) |
| Email Enabled | ✅ Yes | Immediately (next notification) |
| Thread Pool Size | ❌ No (409 Conflict) | Next batch run |
| Chunk Size | ❌ No (409 Conflict) | Next batch run |
| Concurrent Threads | ❌ No (409 Conflict) | Next batch run |

**Key Point:** Worker configuration changes are **persisted immediately** but **applied on next batch execution**.

This design provides:
- ✅ Safety (no mid-execution changes)
- ✅ Predictability (current run unaffected)
- ✅ Flexibility (easy to change for next run)
- ✅ Admin UI control (no code changes needed)
