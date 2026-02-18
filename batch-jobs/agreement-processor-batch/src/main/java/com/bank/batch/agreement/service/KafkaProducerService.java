package com.bank.batch.agreement.service;

import com.bank.batch.agreement.dto.ProcessedRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class KafkaProducerService {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topicName;

    public KafkaProducerService(KafkaTemplate<String, String> kafkaTemplate,
                                ObjectMapper objectMapper,
                                @Value("${kafka.topics.agreement-records}") String topicName) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topicName = topicName;
    }

    public void sendRecord(ProcessedRecord record) {
        try {
            // Format as CSV: Agreement,Time,Name
            String csvRecord = String.format("%s,%s,%s",
                    record.getAgreement(),
                    record.getTime(),
                    record.getName()
            );

            log.debug("Sending record to Kafka topic {}: {}", topicName, csvRecord);

            CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(topicName, csvRecord);

            future.whenComplete((result, ex) -> {
                if (ex == null) {
                    log.debug("Sent message=[{}] with offset=[{}]",
                            csvRecord,
                            result.getRecordMetadata().offset());
                } else {
                    log.error("Unable to send message=[{}] due to : {}", csvRecord, ex.getMessage());
                }
            });

        } catch (Exception e) {
            log.error("Error sending record to Kafka: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to send record to Kafka", e);
        }
    }
}
