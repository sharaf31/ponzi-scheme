package com.bank.batch.agreement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailConfigurationRequest {
    private Boolean emailEnabled;
    private String emailRecipients; // Comma-separated list of email addresses
}
