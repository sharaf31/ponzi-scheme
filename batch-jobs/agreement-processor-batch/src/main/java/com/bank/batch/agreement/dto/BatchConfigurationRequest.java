package com.bank.batch.agreement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchConfigurationRequest {
    private Integer concurrentThreads;
    private Integer chunkSize;
    private Integer threadPoolSize;
}
