#!/bin/bash

# Agreement Processor Batch - Quick Start Script

echo "=========================================="
echo "Agreement Processor Batch Job"
echo "=========================================="
echo ""

# Check if input directory exists
if [ ! -d "input" ]; then
    echo "Creating input directory..."
    mkdir -p input
fi

# Check if there are CSV files
CSV_COUNT=$(find input -name "*.csv" | wc -l)
if [ $CSV_COUNT -eq 0 ]; then
    echo "WARNING: No CSV files found in input directory!"
    echo "Please add CSV files to ./input/ before running the batch"
    echo ""
    read -p "Do you want to use the sample file? (y/n): " USE_SAMPLE
    if [ "$USE_SAMPLE" = "y" ]; then
        echo "Creating sample-agreements.csv..."
        cat > input/sample-agreements.csv << 'EOF'
AGR001
AGR002
AGR003
AGR004
AGR005
AGR006
AGR007
AGR008
AGR009
AGR010
EOF
        echo "Sample file created!"
    else
        echo "Exiting. Please add CSV files to ./input/ and try again."
        exit 1
    fi
fi

echo ""
echo "Files to process:"
ls -lh input/*.csv
echo ""

# Check prerequisites
echo "Checking prerequisites..."
echo ""

# Check PostgreSQL
echo -n "Checking PostgreSQL connection... "
if command -v psql &> /dev/null; then
    if psql -h localhost -p 5432 -U admin -d appdb -c "SELECT 1" &> /dev/null; then
        echo "✓ Connected"
    else
        echo "✗ Cannot connect"
        echo "  Please ensure PostgreSQL is running on localhost:5432"
        echo "  Database: appdb, User: admin, Password: admin123"
    fi
else
    echo "⚠ psql not found, skipping check"
fi

# Check Kafka
echo -n "Checking Kafka... "
if nc -z localhost 9092 2>/dev/null; then
    echo "✓ Running"
else
    echo "✗ Not running"
    echo "  Please start Kafka on localhost:9092"
fi

# Check Generate API
echo -n "Checking Generate API... "
if curl -s http://localhost:7070/api/generate/TEST &> /dev/null; then
    echo "✓ Available"
else
    echo "✗ Not available"
    echo "  Please start the Generate API on http://localhost:7070"
fi

echo ""
read -p "Continue with batch execution? (y/n): " CONTINUE

if [ "$CONTINUE" != "y" ]; then
    echo "Exiting..."
    exit 0
fi

echo ""
echo "Starting Agreement Processor Batch..."
echo "=========================================="
echo ""

# Check if JAR exists
if [ -f "target/agreement-processor-batch-1.0.0-SNAPSHOT.jar" ]; then
    echo "Running JAR file..."
    java -jar target/agreement-processor-batch-1.0.0-SNAPSHOT.jar
else
    echo "JAR not found. Building with Maven..."
    if command -v mvn &> /dev/null; then
        mvn clean package -DskipTests
        if [ $? -eq 0 ]; then
            echo ""
            echo "Build successful! Running batch..."
            java -jar target/agreement-processor-batch-1.0.0-SNAPSHOT.jar
        else
            echo "Build failed. Please check the errors above."
            exit 1
        fi
    else
        echo "Maven not found. Please build the project manually."
        exit 1
    fi
fi

echo ""
echo "=========================================="
echo "Batch execution completed!"
echo "=========================================="
echo ""
echo "Check results:"
echo "  Database: SELECT * FROM drum.agreement_records;"
echo "  Errors:   SELECT * FROM drum.bad_records;"
echo "  Kafka:    kafka-console-consumer --bootstrap-server localhost:9092 --topic agreement-records --from-beginning"
echo ""
