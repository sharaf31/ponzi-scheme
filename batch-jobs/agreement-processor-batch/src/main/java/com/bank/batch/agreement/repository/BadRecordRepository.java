package com.bank.batch.agreement.repository;

import com.bank.batch.agreement.entity.BadRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BadRecordRepository extends JpaRepository<BadRecord, Long> {
    List<BadRecord> findByJobExecutionId(Long jobExecutionId);
}
