package com.groundtruth.service;

import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.Notification;
import com.groundtruth.repository.NotificationRepository;
import com.groundtruth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class NotificationService {

    private static final Map<String, String> SUBMITTED_PREFIX = Map.of(
            "en", "Report Submitted",
            "te", "ఫిర్యాదు సమర్పించబడింది",
            "hi", "रिपोर्ट दर्ज की गई",
            "ta", "புகார் சமர்ப்பிக்கப்பட்டது",
            "kn", "ವರದಿ ಸಲ್ಲಿಸಲಾಗಿದೆ",
            "mr", "तक्रार नोंदवली गेली",
            "bn", "রিপোর্ট জমা হয়েছে",
            "ml", "റിപ്പോർട്ട് സമർപ്പിച്ചു"
    );

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Autowired(required = false)
    private MonitoringService monitoringService;

    public NotificationService(NotificationRepository notificationRepository,
                               UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    public void notifyUser(String cityId, String userId, String title, String message, String incidentId, String reportId) {
        if (userId == null || userId.isBlank()) return;
        String lang = userRepository.findById(userId)
                .map(u -> u.getPreferredLanguage() != null ? u.getPreferredLanguage() : "en")
                .orElse("en");

        String localizedTitle = title;
        if (title != null && title.startsWith("Report Submitted:") && SUBMITTED_PREFIX.containsKey(lang)) {
            localizedTitle = SUBMITTED_PREFIX.get(lang) + title.substring("Report Submitted".length());
        }

        Notification notification = new Notification();
        notification.setCityId(cityId);
        notification.setUserId(userId);
        notification.setTitle(localizedTitle);
        notification.setMessage(message);
        notification.setIncidentId(incidentId);
        notification.setReportId(reportId);
        notification.setRead(false);
        try {
            notificationRepository.save(notification);
            if (monitoringService != null) monitoringService.recordNotificationOutcome(true);
        } catch (RuntimeException ex) {
            if (monitoringService != null) monitoringService.recordNotificationOutcome(false);
            throw ex;
        }
    }

    public Page<Notification> getUserNotifications(String userId, Pageable pageable) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }

    public Notification markAsRead(String id, String userId) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        if (!userId.equals(n.getUserId())) {
            throw new AccessDeniedException("Cannot modify another user's notification.");
        }
        n.setRead(true);
        return notificationRepository.save(n);
    }
}
