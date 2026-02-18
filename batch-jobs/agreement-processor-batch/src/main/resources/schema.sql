-- Agreement Processor Batch - Database Schema
-- Schema: drum

-- Create schema if it doesn't exist
CREATE SCHEMA IF NOT EXISTS drum;

-- Set search path
SET search_path TO drum;

-- Agreement Records Table
CREATE TABLE IF NOT EXISTS drum.agreement_records (
    id BIGSERIAL PRIMARY KEY,
    agreement TEXT,
    time TEXT,
    name TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    job_execution_id BIGINT
);

-- Create index for better query performance
CREATE INDEX IF NOT EXISTS idx_agreement_records_job_exec
ON drum.agreement_records(job_execution_id);

-- Bad Records Table
CREATE TABLE IF NOT EXISTS drum.bad_records (
    id BIGSERIAL PRIMARY KEY,
    raw_data TEXT,
    error_message TEXT,
    error_type VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    job_execution_id BIGINT
);

-- Create index for better query performance
CREATE INDEX IF NOT EXISTS idx_bad_records_job_exec
ON drum.bad_records(job_execution_id);

-- Batch Job Registry Table
CREATE TABLE IF NOT EXISTS drum.batch_job_registry (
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

-- Create index for job name lookups
CREATE INDEX IF NOT EXISTS idx_batch_job_registry_name
ON drum.batch_job_registry(job_name);

-- Batch Events Table (for Admin UI monitoring)
CREATE TABLE IF NOT EXISTS drum.batch_events (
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

-- Create indexes for better query performance on batch_events
CREATE INDEX IF NOT EXISTS idx_batch_events_job_name
ON drum.batch_events(job_name);

CREATE INDEX IF NOT EXISTS idx_batch_events_job_exec_id
ON drum.batch_events(job_execution_id);

CREATE INDEX IF NOT EXISTS idx_batch_events_event_type
ON drum.batch_events(event_type);

CREATE INDEX IF NOT EXISTS idx_batch_events_created_at
ON drum.batch_events(created_at);

-- Comments for documentation
COMMENT ON TABLE drum.agreement_records IS 'Stores successfully processed agreement records';
COMMENT ON TABLE drum.bad_records IS 'Stores failed records with error details';
COMMENT ON TABLE drum.batch_job_registry IS 'Registry for batch job configurations';
COMMENT ON TABLE drum.batch_events IS 'Stores batch execution events for Admin UI monitoring';

COMMENT ON COLUMN drum.agreement_records.agreement IS 'Agreement ID from input file';
COMMENT ON COLUMN drum.agreement_records.time IS 'UTC datetime from Time API';
COMMENT ON COLUMN drum.agreement_records.name IS 'Name from Generate API';

COMMENT ON COLUMN drum.bad_records.error_type IS 'Type: READ_ERROR, PROCESS_ERROR, or WRITE_ERROR';

COMMENT ON COLUMN drum.batch_job_registry.email_recipients IS 'Comma-separated list of email addresses configured from Admin UI';
COMMENT ON COLUMN drum.batch_job_registry.is_running IS 'Indicates if the batch job is currently running';
COMMENT ON COLUMN drum.batch_job_registry.thread_pool_size IS 'Number of worker threads for parallel processing';

COMMENT ON COLUMN drum.batch_events.event_type IS 'Type: STARTED, COMPLETED, FAILED, or STOPPED';
COMMENT ON COLUMN drum.batch_events.duration_ms IS 'Job execution duration in milliseconds';
