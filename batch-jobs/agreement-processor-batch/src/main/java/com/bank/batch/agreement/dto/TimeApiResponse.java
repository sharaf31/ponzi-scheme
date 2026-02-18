package com.bank.batch.agreement.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TimeApiResponse {

    @JsonProperty("utc_datetime")
    private String utcDatetime;

    private String timezone;
    private String datetime;

    // Add other fields as needed from the API response
}
