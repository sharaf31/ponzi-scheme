package com.bank.batch.apisync;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ApiSyncBatchApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiSyncBatchApplication.class, args);
    }
}
