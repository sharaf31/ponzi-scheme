package com.bank.batch.agreement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = {"com.bank.batch.agreement", "com.bank.batch.common"})
public class AgreementProcessorBatchApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgreementProcessorBatchApplication.class, args);
    }
}
