package com.groundtruth.repository;

import com.groundtruth.model.WebhookSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscription, String> {
    List<WebhookSubscription> findByCityIdOrderByCreatedAtDesc(String cityId);
}
