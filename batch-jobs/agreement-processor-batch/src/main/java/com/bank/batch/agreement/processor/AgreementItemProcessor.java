package com.bank.batch.agreement.processor;

import com.bank.batch.agreement.client.GenerateApiClient;
import com.bank.batch.agreement.client.TimeApiClient;
import com.bank.batch.agreement.dto.AgreementInputRecord;
import com.bank.batch.agreement.dto.ProcessedRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AgreementItemProcessor implements ItemProcessor<AgreementInputRecord, ProcessedRecord> {

    private final TimeApiClient timeApiClient;
    private final GenerateApiClient generateApiClient;

    public AgreementItemProcessor(TimeApiClient timeApiClient, GenerateApiClient generateApiClient) {
        this.timeApiClient = timeApiClient;
        this.generateApiClient = generateApiClient;
    }

    @Override
    public ProcessedRecord process(AgreementInputRecord item) throws Exception {
        log.debug("Processing agreement ID: {} from line: {}", item.getAgreementId(), item.getLineNumber());

        try {
            // Call Time API to get UTC datetime
            String utcDatetime = timeApiClient.getCurrentTime();

            // Call Generate API to get name
            String name = generateApiClient.generateName(item.getAgreementId());

            // Build the processed record
            ProcessedRecord processedRecord = ProcessedRecord.builder()
                    .agreement(item.getAgreementId())
                    .time(utcDatetime)
                    .name(name)
                    .build();

            log.debug("Successfully processed record: {}", processedRecord);
            return processedRecord;

        } catch (Exception e) {
            log.error("Error processing agreement ID: {} - {}", item.getAgreementId(), e.getMessage());
            throw e; // Let the skip policy handle it
        }
    }
}
