package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.exception.AiProviderUnavailableException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class AIUsagePolicyService {

    private final AppProperties appProperties;
    private final Map<String, AtomicInteger> dailyCityUsage = new ConcurrentHashMap<>();

    public AIUsagePolicyService(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public void checkAndConsumeQuota(String cityId) {
        int limit = Math.max(1, appProperties.getAi().getDailyLimitPerCity());
        String key = (cityId != null ? cityId : "default") + ":" + LocalDate.now();
        AtomicInteger counter = dailyCityUsage.computeIfAbsent(key, k -> new AtomicInteger(0));
        int current = counter.incrementAndGet();
        if (current > limit) {
            counter.decrementAndGet();
            throw new AiProviderUnavailableException(
                    "Daily AI analysis usage limit reached for city '" + cityId + "'. Please review manually or try later.");
        }
    }

    public int getTodayUsageCount(String cityId) {
        String key = (cityId != null ? cityId : "default") + ":" + LocalDate.now();
        AtomicInteger counter = dailyCityUsage.get(key);
        return counter != null ? counter.get() : 0;
    }

    public double estimatedCostPerCall() {
        return appProperties.getAi().getEstimatedCostPerCallUsd();
    }
}
