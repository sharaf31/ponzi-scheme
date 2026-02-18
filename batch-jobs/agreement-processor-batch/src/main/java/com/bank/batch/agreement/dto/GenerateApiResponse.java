package com.bank.batch.agreement.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GenerateApiResponse {

    @JsonProperty("name")
    private String name;

    private String id;

    // Add other fields as needed from the API response
}
