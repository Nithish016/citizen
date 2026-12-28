package com.groundtruth.integration;

/**
 * Contract for future authorized official SMS/WhatsApp/Email dispatch systems.
 */
public interface OfficialNotificationGateway {
    boolean isAuthorized();
    void sendOfficialUpdate(String cityId, String recipientChannel, String message);
}
