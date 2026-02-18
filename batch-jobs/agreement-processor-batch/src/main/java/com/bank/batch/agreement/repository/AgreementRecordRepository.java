package com.bank.batch.agreement.repository;

import com.bank.batch.agreement.entity.AgreementRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AgreementRecordRepository extends JpaRepository<AgreementRecord, Long> {
    List<AgreementRecord> findByJobExecutionId(Long jobExecutionId);
}
