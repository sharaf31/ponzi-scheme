package com.bank.batch.admin.repository;

import com.bank.batch.admin.model.BatchCommand;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BatchCommandRepository extends JpaRepository<BatchCommand, Long> {

    List<BatchCommand> findByBatchIdOrderByCreatedAtDesc(String batchId);

    List<BatchCommand> findByStatus(BatchCommand.CommandStatus status);

    @Query("SELECT c FROM BatchCommand c ORDER BY c.createdAt DESC")
    Page<BatchCommand> findRecentCommands(Pageable pageable);

    @Query("SELECT c FROM BatchCommand c WHERE c.batchId = :batchId ORDER BY c.createdAt DESC")
    Page<BatchCommand> findByBatchIdOrderByCreatedAtDesc(String batchId, Pageable pageable);

    List<BatchCommand> findByExecutionId(Long executionId);
}
