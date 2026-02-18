package com.bank.batch.fileprocessor.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InputRecord {
    private String id;
    private String name;
    private BigDecimal amount;
    private String date;
}
