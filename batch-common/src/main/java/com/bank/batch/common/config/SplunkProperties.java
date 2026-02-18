package com.bank.batch.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "batch.splunk")
public class SplunkProperties {

    /**
     * Enable/disable Splunk logging
     */
    private boolean enabled = true;

    /**
     * Forwarding mode: 'file' for Universal Forwarder, 'hec' for HTTP Event Collector
     */
    private String forwardingMode = "file";

    /**
     * Directory for Splunk log files (when mode is 'file')
     */
    private String logDirectory = "/var/log/batch/splunk";

    /**
     * Splunk HEC URL (when mode is 'hec')
     */
    private String hecUrl;

    /**
     * Splunk HEC token (when mode is 'hec')
     */
    private String hecToken;

    /**
     * Sourcetype for Splunk events
     */
    private String sourcetype = "batch:events";

    /**
     * Source identifier
     */
    private String source = "batch-platform";

    /**
     * Index name (optional)
     */
    private String index;

    /**
     * Batch size for HEC forwarding
     */
    private int batchSize = 100;

    /**
     * Flush interval in milliseconds
     */
    private long flushIntervalMs = 5000;
}
