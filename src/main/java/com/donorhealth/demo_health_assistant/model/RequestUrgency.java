package com.donorhealth.demo_health_assistant.model;

/**
 * Clinical urgency of a hospital blood request. It is shown in alerts and
 * does not bypass any matching or authorisation rule.
 */
public enum RequestUrgency {
    NORMAL,
    URGENT,
    CRITICAL
}
