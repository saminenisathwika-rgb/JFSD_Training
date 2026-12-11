package com.example.approvalflow.config;

import com.example.approvalflow.enums.RequestPriority;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Reads workflow.* values from application.properties. */
@ConfigurationProperties(prefix = "workflow")
public class WorkflowProperties {

    private long slaHoursLow = 72;
    private long slaHoursMedium = 48;
    private long slaHoursHigh = 24;
    private long slaHoursCritical = 4;

    public long slaHoursFor(RequestPriority priority) {
        return switch (priority) {
            case LOW -> slaHoursLow;
            case MEDIUM -> slaHoursMedium;
            case HIGH -> slaHoursHigh;
            case CRITICAL -> slaHoursCritical;
        };
    }

    public long getSlaHoursLow() { return slaHoursLow; }
    public void setSlaHoursLow(long v) { this.slaHoursLow = v; }
    public long getSlaHoursMedium() { return slaHoursMedium; }
    public void setSlaHoursMedium(long v) { this.slaHoursMedium = v; }
    public long getSlaHoursHigh() { return slaHoursHigh; }
    public void setSlaHoursHigh(long v) { this.slaHoursHigh = v; }
    public long getSlaHoursCritical() { return slaHoursCritical; }
    public void setSlaHoursCritical(long v) { this.slaHoursCritical = v; }
}
