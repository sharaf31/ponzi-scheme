package com.bank.batch.agreement.client;

import com.bank.batch.agreement.dto.TimeApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Component
public class TimeApiClient {

    private final RestTemplate restTemplate;
    private final String timeApiUrl;

    public TimeApiClient(RestTemplate restTemplate,
                         @Value("${api.timezone.url}") String timeApiUrl) {
        this.restTemplate = restTemplate;
        this.timeApiUrl = timeApiUrl;
    }

    public String getCurrentTime() {
        try {
            log.debug("Calling Time API: {}", timeApiUrl);
            ResponseEntity<TimeApiResponse> response = restTemplate.getForEntity(
                    timeApiUrl,
                    TimeApiResponse.class
            );

            if (response.getBody() != null && response.getBody().getUtcDatetime() != null) {
                String utcDatetime = response.getBody().getUtcDatetime();
                log.debug("Received UTC datetime: {}", utcDatetime);
                return utcDatetime;
            } else {
                throw new RuntimeException("Time API returned null or empty response");
            }
        } catch (Exception e) {
            log.error("Error calling Time API: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to fetch time from API", e);
        }
    }
}
