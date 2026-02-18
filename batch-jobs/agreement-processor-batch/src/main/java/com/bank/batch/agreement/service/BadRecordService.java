package com.bank.batch.agreement.service;

import com.bank.batch.agreement.entity.BadRecord;
import com.bank.batch.agreement.repository.BadRecordRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class BadRecordService {

    private final BadRecordRepository badRecordRepository;

    public BadRecordService(BadRecordRepository badRecordRepository) {
        this.badRecordRepository = badRecordRepository;
    }

    public void saveBadRecord(String rawData, String errorMessage, String errorType, Long jobExecutionId) {
        try {
            BadRecord badRecord = BadRecord.builder()
                    .rawData(rawData)
                    .errorMessage(errorMessage)
                    .errorType(errorType)
                    .jobExecutionId(jobExecutionId)
                    .build();

            badRecordRepository.save(badRecord);
            log.info("Saved bad record to database. Error: {}", errorMessage);
        } catch (Exception e) {
            log.error("Failed to save bad record: {}", e.getMessage(), e);
        }
    }
}
