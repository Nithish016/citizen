package com.groundtruth.integration;

import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class UnconfiguredBillingGateway implements BillingGateway {

    @Override
    public String providerName() {
        return "none (billing & payments disabled)";
    }

    @Override
    public boolean isPaymentConfigured() {
        return false;
    }

    @Override
    public Map<String, Object> describePlan(String tierCode) {
        String tier = tierCode != null ? tierCode.trim().toUpperCase() : "COMMUNITY";
        return switch (tier) {
            case "ENTERPRISE" -> Map.of(
                    "tier", "ENTERPRISE",
                    "billingConfigured", false,
                    "monthlyApiQuota", 50000,
                    "features", "Multi-city analytics, webhook integrations, dedicated SLA (requires formal agreement)"
            );
            case "ORGANIZATION" -> Map.of(
                    "tier", "ORGANIZATION",
                    "billingConfigured", false,
                    "monthlyApiQuota", 5000,
                    "features", "Organization dashboard, anonymized exports, volunteer coordination"
            );
            default -> Map.of(
                    "tier", "COMMUNITY",
                    "billingConfigured", false,
                    "monthlyApiQuota", 500,
                    "features", "Free citizen reporting, public map, transparency dashboard"
            );
        };
    }
}
