package com.bank.batch.fileprocessor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FileProcessorBatchApplication {

    public static void main(String[] args) {
        SpringApplication.run(FileProcessorBatchApplication.class, args);
    }
}
