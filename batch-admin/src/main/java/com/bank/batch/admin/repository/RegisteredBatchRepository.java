package com.bank.batch.admin.repository;

import com.bank.batch.admin.model.RegisteredBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RegisteredBatchRepository extends JpaRepository<RegisteredBatch, String> {

    @Query("SELECT DISTINCT b FROM RegisteredBatch b LEFT JOIN FETCH b.instances")
    List<RegisteredBatch> findAllWithInstances();
}
