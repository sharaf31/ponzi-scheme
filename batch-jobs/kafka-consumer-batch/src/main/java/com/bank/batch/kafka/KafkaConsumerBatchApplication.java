package com.bank.batch.kafka;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class KafkaConsumerBatchApplication {

    public static void main(String[] args) {
        SpringApplication.run(KafkaConsumerBatchApplication.class, args);
    }
}
