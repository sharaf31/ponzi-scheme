package com.bank.batch.common.logging;

import com.bank.batch.common.model.BatchEvent;

/**
 * Interface for forwarding batch events to Splunk.
 * Implementations can use file-based forwarding (for Universal Forwarder)
 * or HTTP Event Collector (HEC) for direct forwarding.
 */
@FunctionalInterface
public interface SplunkForwarder {

    /**
     * Forward a batch event to Splunk.
     *
     * @param event the batch event to forward
     */
    void forward(BatchEvent event);
}
