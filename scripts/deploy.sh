#!/bin/bash
# Batch Platform Deployment Script
# For air-gapped Linux environments

set -e

# Configuration
INSTALL_DIR="/opt/batch-platform"
LOG_DIR="/var/log/batch"
SPLUNK_LOG_DIR="/var/log/batch/splunk"
DATA_DIR="/var/lib/batch"
BATCH_USER="batchuser"
BATCH_GROUP="batchgroup"

echo "=========================================="
echo "Batch Platform Deployment Script"
echo "=========================================="

# Check if running as root
if [ "$EUID" -ne 0 ]; then
    echo "Please run as root"
    exit 1
fi

# Create user and group
echo "Creating batch user and group..."
groupadd -f $BATCH_GROUP
id -u $BATCH_USER &>/dev/null || useradd -r -g $BATCH_GROUP -s /sbin/nologin $BATCH_USER

# Create directories
echo "Creating directories..."
mkdir -p $INSTALL_DIR/{admin,jobs,lib}
mkdir -p $LOG_DIR
mkdir -p $SPLUNK_LOG_DIR
mkdir -p $DATA_DIR
mkdir -p /tmp/batch/input

# Set ownership
chown -R $BATCH_USER:$BATCH_GROUP $INSTALL_DIR
chown -R $BATCH_USER:$BATCH_GROUP $LOG_DIR
chown -R $BATCH_USER:$BATCH_GROUP $DATA_DIR
chown -R $BATCH_USER:$BATCH_GROUP /tmp/batch

# Copy JAR files (assumes they're in current directory)
echo "Copying application files..."
if [ -f "batch-admin/target/batch-admin-1.0.0-SNAPSHOT.jar" ]; then
    cp batch-admin/target/batch-admin-1.0.0-SNAPSHOT.jar $INSTALL_DIR/admin/batch-admin.jar
fi

if [ -f "batch-jobs/file-processor-batch/target/file-processor-batch-1.0.0-SNAPSHOT.jar" ]; then
    mkdir -p $INSTALL_DIR/jobs/file-processor
    cp batch-jobs/file-processor-batch/target/file-processor-batch-1.0.0-SNAPSHOT.jar \
       $INSTALL_DIR/jobs/file-processor/file-processor-batch.jar
fi

# Create systemd service for batch-admin
echo "Creating systemd services..."
cat > /etc/systemd/system/batch-admin.service << 'EOF'
[Unit]
Description=Batch Admin Dashboard
After=network.target postgresql.service

[Service]
Type=simple
User=batchuser
Group=batchgroup
WorkingDirectory=/opt/batch-platform/admin
ExecStart=/usr/bin/java -Xmx512m -Dspring.profiles.active=prod -jar batch-admin.jar
Restart=always
RestartSec=10
StandardOutput=append:/var/log/batch/batch-admin.log
StandardError=append:/var/log/batch/batch-admin-error.log

# Environment variables
Environment=DB_HOST=localhost
Environment=DB_PORT=5432
Environment=DB_NAME=batchdb
Environment=DB_USER=batch
Environment=DB_PASSWORD=batch

[Install]
WantedBy=multi-user.target
EOF

# Create systemd service for file-processor-batch
cat > /etc/systemd/system/file-processor-batch.service << 'EOF'
[Unit]
Description=File Processor Batch
After=network.target postgresql.service batch-admin.service

[Service]
Type=simple
User=batchuser
Group=batchgroup
WorkingDirectory=/opt/batch-platform/jobs/file-processor
ExecStart=/usr/bin/java -Xmx1g -Dspring.profiles.active=prod -jar file-processor-batch.jar
Restart=always
RestartSec=10
StandardOutput=append:/var/log/batch/file-processor-batch.log
StandardError=append:/var/log/batch/file-processor-batch-error.log

# Environment variables
Environment=BATCH_ADMIN_URL=http://localhost:8080
Environment=DB_HOST=localhost
Environment=DB_PORT=5432
Environment=DB_NAME=batchdb
Environment=DB_USER=batch
Environment=DB_PASSWORD=batch

[Install]
WantedBy=multi-user.target
EOF

# Reload systemd
systemctl daemon-reload

# Create production config files
echo "Creating production configuration..."
mkdir -p $INSTALL_DIR/admin/config
cat > $INSTALL_DIR/admin/config/application-prod.yml << 'EOF'
spring:
  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:batchdb}
    username: ${DB_USER:batch}
    password: ${DB_PASSWORD:batch}
    driver-class-name: org.postgresql.Driver

  jpa:
    hibernate:
      ddl-auto: validate

server:
  port: 8080

logging:
  level:
    com.bank.batch: INFO
  file:
    name: /var/log/batch/batch-admin.log
EOF

mkdir -p $INSTALL_DIR/jobs/file-processor/config
cat > $INSTALL_DIR/jobs/file-processor/config/application-prod.yml << 'EOF'
spring:
  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:batchdb}
    username: ${DB_USER:batch}
    password: ${DB_PASSWORD:batch}
    driver-class-name: org.postgresql.Driver

batch:
  registry:
    admin-url: ${BATCH_ADMIN_URL:http://localhost:8080}

  file:
    drop:
      directory: /tmp/batch/input

  splunk:
    log-directory: /var/log/batch/splunk

logging:
  file:
    name: /var/log/batch/file-processor-batch.log
EOF

# Set final permissions
chown -R $BATCH_USER:$BATCH_GROUP $INSTALL_DIR

echo ""
echo "=========================================="
echo "Deployment Complete!"
echo "=========================================="
echo ""
echo "Next steps:"
echo "1. Configure PostgreSQL and create database:"
echo "   CREATE DATABASE batchdb;"
echo "   CREATE USER batch WITH PASSWORD 'your-password';"
echo "   GRANT ALL PRIVILEGES ON DATABASE batchdb TO batch;"
echo ""
echo "2. Update environment variables in systemd services"
echo "3. Start services:"
echo "   systemctl enable batch-admin"
echo "   systemctl start batch-admin"
echo "   systemctl enable file-processor-batch"
echo "   systemctl start file-processor-batch"
echo ""
echo "4. Access dashboard at http://localhost:8080"
echo ""
echo "5. Configure Splunk Universal Forwarder to monitor:"
echo "   $SPLUNK_LOG_DIR"
