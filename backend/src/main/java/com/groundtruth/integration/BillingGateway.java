package com.groundtruth.integration;

import java.util.Map;

/**
 * Future optional billing interface for organization/enterprise plans.
 * Citizens must never be charged for core civic reporting.
 */
public interface BillingGateway {
    String providerName();
    boolean isPaymentConfigured();
    Map<String, Object> describePlan(String tierCode);
}
