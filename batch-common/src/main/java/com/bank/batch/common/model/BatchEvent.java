package com.bank.batch.common.model;

public interface BatchEvent {
    String getEventType();
    String getBatchId();
    String getInstanceId();
    String getJobName();
    Long getExecutionId();
}
