package com.bank.batch.admin.repository;

import com.bank.batch.admin.model.JobExecutionLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface JobExecutionLogRepository extends JpaRepository<JobExecutionLog, Long> {

    Optional<JobExecutionLog> findByBatchIdAndExecutionId(String batchId, Long executionId);

    Page<JobExecutionLog> findByBatchId(String batchId, Pageable pageable);

    Page<JobExecutionLog> findByBatchIdAndJobName(String batchId, String jobName, Pageable pageable);

    Page<JobExecutionLog> findByBatchIdAndStatus(String batchId, JobExecutionLog.JobStatus status, Pageable pageable);

    Page<JobExecutionLog> findByBatchIdAndJobNameAndStatus(
            String batchId, String jobName, JobExecutionLog.JobStatus status, Pageable pageable);

    @Query("SELECT j FROM JobExecutionLog j WHERE j.startTime >= :since ORDER BY j.startTime DESC")
    List<JobExecutionLog> findRecentExecutions(@Param("since") Instant since, Pageable pageable);

    @Query("SELECT j FROM JobExecutionLog j WHERE j.status = 'STARTED' ORDER BY j.startTime DESC")
    List<JobExecutionLog> findRunningJobs();

    @Query("SELECT COUNT(j) FROM JobExecutionLog j WHERE j.batchId = :batchId AND j.status = :status")
    long countByBatchIdAndStatus(@Param("batchId") String batchId, @Param("status") JobExecutionLog.JobStatus status);

    @Query("SELECT AVG(j.elapsedTimeMs) FROM JobExecutionLog j WHERE j.batchId = :batchId AND j.jobName = :jobName AND j.status = 'COMPLETED'")
    Double getAverageElapsedTime(@Param("batchId") String batchId, @Param("jobName") String jobName);

    Optional<JobExecutionLog> findByExecutionId(Long executionId);

    long countByBatchId(String batchId);
}
