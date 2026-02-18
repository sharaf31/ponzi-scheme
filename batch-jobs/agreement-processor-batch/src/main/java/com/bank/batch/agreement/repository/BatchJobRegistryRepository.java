package com.bank.batch.agreement.repository;

import com.bank.batch.agreement.entity.BatchJobRegistry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BatchJobRegistryRepository extends JpaRepository<BatchJobRegistry, Long> {
    Optional<BatchJobRegistry> findByJobName(String jobName);
}
