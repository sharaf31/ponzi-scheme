package com.bank.batch.admin.repository;

import com.bank.batch.admin.model.BatchInstance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface BatchInstanceRepository extends JpaRepository<BatchInstance, String> {

    List<BatchInstance> findByBatchBatchId(String batchId);

    Optional<BatchInstance> findByBatchBatchIdAndInstanceId(String batchId, String instanceId);

    @Query("SELECT i FROM BatchInstance i WHERE i.lastHeartbeat < :threshold")
    List<BatchInstance> findStaleInstances(@Param("threshold") Instant threshold);

    List<BatchInstance> findByBatch_BatchIdAndStatus(String batchId, BatchInstance.InstanceStatus status);
}
