package com.bank.batch.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlResponse {
    private boolean success;
    private String message;
    private Long executionId;
}
