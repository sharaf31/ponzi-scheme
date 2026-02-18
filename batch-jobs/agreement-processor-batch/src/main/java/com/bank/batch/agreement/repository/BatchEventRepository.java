package com.bank.batch.agreement.repository;

import com.bank.batch.agreement.entity.BatchEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface BatchEventRepository extends JpaRepository<BatchEvent, Long> {
    List<BatchEvent> findByJobName(String jobName);
    List<BatchEvent> findByJobExecutionId(Long jobExecutionId);
    List<BatchEvent> findByEventType(String eventType);
    List<BatchEvent> findByCreatedAtAfter(LocalDateTime after);
}
