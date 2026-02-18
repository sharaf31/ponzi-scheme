package com.bank.batch.agreement.client;

import com.bank.batch.agreement.dto.GenerateApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Component
public class GenerateApiClient {

    private final RestTemplate restTemplate;
    private final String generateApiUrl;

    public GenerateApiClient(RestTemplate restTemplate,
                             @Value("${api.generate.url}") String generateApiUrl) {
        this.restTemplate = restTemplate;
        this.generateApiUrl = generateApiUrl;
    }

    public String generateName(String id) {
        try {
            String url = generateApiUrl + "/" + id;
            log.debug("Calling Generate API: {}", url);

            ResponseEntity<GenerateApiResponse> response = restTemplate.getForEntity(
                    url,
                    GenerateApiResponse.class
            );

            if (response.getBody() != null && response.getBody().getName() != null) {
                String name = response.getBody().getName();
                log.debug("Received name: {}", name);
                return name;
            } else {
                throw new RuntimeException("Generate API returned null or empty response");
            }
        } catch (Exception e) {
            log.error("Error calling Generate API for id {}: {}", id, e.getMessage(), e);
            throw new RuntimeException("Failed to generate name from API for id: " + id, e);
        }
    }
}
