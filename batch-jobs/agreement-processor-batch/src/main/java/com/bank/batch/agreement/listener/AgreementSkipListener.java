package com.bank.batch.agreement.listener;

import com.bank.batch.agreement.dto.AgreementInputRecord;
import com.bank.batch.agreement.dto.ProcessedRecord;
import com.bank.batch.agreement.service.BadRecordService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.SkipListener;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.scope.context.StepContext;
import org.springframework.batch.core.scope.context.StepSynchronizationManager;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AgreementSkipListener implements SkipListener<AgreementInputRecord, ProcessedRecord> {

    private final BadRecordService badRecordService;

    public AgreementSkipListener(BadRecordService badRecordService) {
        this.badRecordService = badRecordService;
    }

    @Override
    public void onSkipInRead(Throwable t) {
        log.error("Skipped record during READ: {}", t.getMessage());
        Long jobExecutionId = getJobExecutionId();
        badRecordService.saveBadRecord("UNKNOWN", t.getMessage(), "READ_ERROR", jobExecutionId);
    }

    @Override
    public void onSkipInProcess(AgreementInputRecord item, Throwable t) {
        log.error("Skipped record during PROCESS: {} - Error: {}", item.getAgreementId(), t.getMessage());
        Long jobExecutionId = getJobExecutionId();
        badRecordService.saveBadRecord(
                item.getAgreementId(),
                t.getMessage(),
                "PROCESS_ERROR",
                jobExecutionId
        );
    }

    @Override
    public void onSkipInWrite(ProcessedRecord item, Throwable t) {
        log.error("Skipped record during WRITE: {} - Error: {}", item.getAgreement(), t.getMessage());
        Long jobExecutionId = getJobExecutionId();
        badRecordService.saveBadRecord(
                String.format("%s,%s,%s", item.getAgreement(), item.getTime(), item.getName()),
                t.getMessage(),
                "WRITE_ERROR",
                jobExecutionId
        );
    }

    private Long getJobExecutionId() {
        try {
            StepExecution stepExecution = StepSynchronizationManager.getContext().getStepExecution();
            return stepExecution.getJobExecutionId();
        } catch (Exception e) {
            log.warn("Could not retrieve job execution ID: {}", e.getMessage());
            return null;
        }
    }
}
