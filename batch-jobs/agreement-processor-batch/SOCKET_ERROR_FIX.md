# Socket Error and Connection Issues - Fix Summary

## Problem Description

When sending commands from batch-admin to the agreement-processor-batch job, two critical errors occur:

### Error 1: On Batch Admin (Server)
```
org.springframework.web.client.ResourceAccessException: I/O error on POST request for
"http://macbookpro.home:8082/api/batch/control/resume": Unexpected end of file from server
Caused by: java.net.SocketException: Unexpected end of file from server
```

### Error 2: On Batch Job (Client)
```
java.net.SocketException: Invalid argument
	at java.base/sun.nio.ch.Net.setIntOption0(Native Method)
	at java.base/sun.nio.ch.SocketAdaptor.setSoLinger(SocketAdaptor.java:250)
	at org.apache.tomcat.util.net.SocketProperties.setProperties(SocketProperties.java:208)
	at org.apache.tomcat.util.net.NioEndpoint.setSocketOptions(NioEndpoint.java:476)
```

## Root Causes

### 1. **Tomcat SO_LINGER Socket Configuration Issue**
- **Cause**: Apache Tomcat defaults to a SO_LINGER value that is invalid on macOS with certain Java versions
- **Impact**: Tomcat acceptor thread fails to set socket options, causing connections to be rejected
- **Platform**: This is a known macOS + Java 17 + Tomcat 10.x issue

### 2. **Component Scanning Issue**
- **Cause**: `@SpringBootApplication` only scans `com.bank.batch.agreement.*` packages
- **Impact**: `BatchControlEndpoint` and `BatchControlState` from `com.bank.batch.common.*` are not loaded
- **Result**: `/api/batch/control/resume` endpoint doesn't exist → 404 or connection reset

### 3. **RestTemplate Timeout Too Short**
- **Cause**: 5-second connect timeout and 10-second read timeout
- **Impact**: When combined with socket issues, requests timeout before proper error responses

### 4. **Java Version Confusion**
- **Built with**: Java 21 (per application logs)
- **Running with**: Java 17 (per `java -version`)
- **Configured**: Java 17 (per pom.xml)
- **Issue**: Potential incompatibilities and unexpected behavior

## Fixes Applied

### Fix 1: Configure Tomcat Socket Options
**File**: `batch-jobs/agreement-processor-batch/src/main/resources/application.yml`

Added Tomcat configuration to disable SO_LINGER (set to -1):
```yaml
server:
  port: 8082
  tomcat:
    connection-timeout: 30000
    threads:
      max: 200
      min-spare: 10
    accept-count: 100
    max-connections: 10000
    # Fix for macOS socket linger issue
    connection-linger: -1
```

**Why this works**: Setting `connection-linger: -1` tells Tomcat to NOT set SO_LINGER socket option, avoiding the macOS invalid argument error.

### Fix 2: Add Component Scanning
**File**: `batch-jobs/agreement-processor-batch/src/main/java/com/bank/batch/agreement/AgreementProcessorBatchApplication.java`

```java
@SpringBootApplication
@ComponentScan(basePackages = {"com.bank.batch.agreement", "com.bank.batch.common"})
public class AgreementProcessorBatchApplication {
    // ...
}
```

**Why this works**: Ensures all `com.bank.batch.common.*` components (including `BatchControlEndpoint`) are scanned and registered.

### Fix 3: Increase RestTemplate Timeouts
**File**: `batch-admin/src/main/java/com/bank/batch/admin/service/BatchControlService.java`

```java
this.restTemplate = restTemplateBuilder
    .setConnectTimeout(Duration.ofSeconds(10))  // was 5
    .setReadTimeout(Duration.ofSeconds(30))      // was 10
    .build();
```

**Why this works**: Gives more time for slow connections and prevents premature timeouts.

### Fix 4: Improve Error Handling in BatchControlEndpoint
**File**: `batch-common/src/main/java/com/bank/batch/common/control/BatchControlEndpoint.java`

Changed response creation to ensure proper serialization:
```java
@PostMapping("/resume")
public ResponseEntity<ControlResponse> resume() {
    log.info("Received resume request for batch instance");
    try {
        controlState.resume();
        log.info("Batch instance resumed successfully");
        ControlResponse response = new ControlResponse(true, "Instance resumed successfully", null);
        return ResponseEntity.ok(response);
    } catch (Exception e) {
        log.error("Error resuming instance: {}", e.getMessage(), e);
        ControlResponse errorResponse = new ControlResponse(false, "Error: " + e.getMessage(), null);
        return ResponseEntity.status(500).body(errorResponse);
    }
}
```

## How to Apply Fixes

### Option 1: Rebuild Everything (Recommended)

1. **Install/Locate Maven**:
   ```bash
   brew install maven
   # or find existing installation
   find /usr/local -name mvn 2>/dev/null
   ```

2. **Rebuild batch-common** (required first):
   ```bash
   cd /Users/sharaf/Documents/codes/batch/batch-platform/batch-common
   mvn clean install -DskipTests
   ```

3. **Rebuild agreement-processor-batch**:
   ```bash
   cd /Users/sharaf/Documents/codes/batch/batch-platform/batch-jobs/agreement-processor-batch
   mvn clean package -DskipTests
   ```

4. **Rebuild batch-admin** (for timeout fix):
   ```bash
   cd /Users/sharaf/Documents/codes/batch/batch-platform/batch-admin
   mvn clean package -DskipTests
   ```

### Option 2: Use IntelliJ IDEA

1. Open the project in IntelliJ
2. Right-click `batch-common` → Maven → Reload Project
3. Right-click `batch-common` → Maven → Install
4. Right-click `agreement-processor-batch` → Maven → Clean → Package
5. Right-click `batch-admin` → Maven → Clean → Package

### Option 3: Use the Parent POM

```bash
cd /Users/sharaf/Documents/codes/batch/batch-platform
mvn clean install -DskipTests
```

## Testing the Fix

1. **Stop all running instances**:
   ```bash
   # Find and kill Java processes
   ps aux | grep agreement-processor-batch
   kill -9 <PID>
   ```

2. **Start the batch job**:
   ```bash
   cd /Users/sharaf/Documents/codes/batch/batch-platform/batch-jobs/agreement-processor-batch
   java -jar target/agreement-processor-batch-1.0.0-SNAPSHOT.jar
   ```

3. **Verify startup**:
   - Check logs for: "Tomcat started on port 8082"
   - No "Error setting socket options" errors
   - Application stays running (doesn't exit)

4. **Test control endpoint**:
   ```bash
   curl -X POST http://localhost:8082/api/batch/control/pause
   curl -X POST http://localhost:8082/api/batch/control/resume
   ```

   Expected response:
   ```json
   {"success":true,"message":"Instance resumed successfully","executionId":null}
   ```

5. **Test from batch-admin UI**:
   - Navigate to the batch instance
   - Click "Pause" button → should succeed
   - Click "Resume" button → should succeed
   - No "Unexpected end of file" errors in logs

## Additional Notes

### Java Version Issue
Consider using the same Java version for building and running:
- Either build with Java 17: Use Maven/Gradle with JAVA_HOME pointing to Java 17
- Or run with Java 21: Update system Java to version 21

### macOS-Specific Socket Issues
If socket errors persist, you can also try:
```yaml
server:
  tomcat:
    additional-tld-skip-patterns: "*.jar"
    basedir: /tmp/tomcat
    accesslog:
      enabled: false
```

### Monitoring
After applying fixes, monitor these logs:
- `batch-jobs/agreement-processor-batch/logs/batch-app.log` - no socket errors
- `batch-admin/logs/batch-app.log` - successful control commands
- Look for: "Successfully registered batch" and "Instance resumed successfully"

## Files Modified

1. ✅ `batch-jobs/agreement-processor-batch/src/main/java/com/bank/batch/agreement/AgreementProcessorBatchApplication.java`
2. ✅ `batch-jobs/agreement-processor-batch/src/main/resources/application.yml`
3. ✅ `batch-common/src/main/java/com/bank/batch/common/config/BatchAutoConfiguration.java`
4. ✅ `batch-common/src/main/java/com/bank/batch/common/control/BatchControlEndpoint.java`
5. ✅ `batch-admin/src/main/java/com/bank/batch/admin/service/BatchControlService.java`

## Summary

The primary issue is the **Tomcat SO_LINGER socket configuration** causing connection failures on macOS. The fix sets `connection-linger: -1` to disable this problematic option. Combined with proper component scanning and increased timeouts, this should resolve all "Unexpected end of file" and socket errors.
