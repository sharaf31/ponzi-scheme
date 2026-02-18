-- Table for processed records
CREATE TABLE IF NOT EXISTS processed_records (
    id VARCHAR(50) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    amount DECIMAL(19,4),
    original_date VARCHAR(50),
    processed_date TIMESTAMP,
    status VARCHAR(50)
);

-- Index for faster queries
CREATE INDEX IF NOT EXISTS idx_processed_records_status ON processed_records(status);
CREATE INDEX IF NOT EXISTS idx_processed_records_date ON processed_records(processed_date);
