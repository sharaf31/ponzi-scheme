package com.bank.batch.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HealthStatus {

    private Status status;
    private Map<String, ComponentHealth> components;

    public enum Status {
        UP, DOWN, DEGRADED
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComponentHealth {
        private Status status;
        private String message;
    }
}
