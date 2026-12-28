package com.groundtruth.service;

import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentComment;
import com.groundtruth.model.IncidentSubscription;
import com.groundtruth.repository.IncidentCommentRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentSubscriptionRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class CommunityService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
    private static final Pattern PHONE_PATTERN = Pattern.compile("(?:\\+?91[-\\s]?)?[6-9]\\d{9}");

    public static final List<String> GUIDELINES = List.of(
            "Keep comments respectful, factual, and focused on observed public civic conditions.",
            "Do not post phone numbers, email addresses, Aadhaar numbers, or home addresses.",
            "Do not post unverified personal accusations or defamatory claims against individuals.",
            "Comments receiving 3 or more spam flags are held automatically for moderator review."
    );

    private final IncidentRepository incidentRepository;
    private final IncidentCommentRepository commentRepository;
    private final IncidentSubscriptionRepository subscriptionRepository;
    private final AuditLogService auditLogService;
    private final CityAccessValidator cityAccessValidator;

    public CommunityService(IncidentRepository incidentRepository,
                            IncidentCommentRepository commentRepository,
                            IncidentSubscriptionRepository subscriptionRepository,
                            AuditLogService auditLogService,
                            CityAccessValidator cityAccessValidator) {
        this.incidentRepository = incidentRepository;
        this.commentRepository = commentRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.auditLogService = auditLogService;
        this.cityAccessValidator = cityAccessValidator;
    }

    public Map<String, Object> getPublicDiscussion(String incidentId, UserPrincipal caller) {
        Incident inc = findIncident(incidentId);
        List<Map<String, Object>> comments = commentRepository.findByIncidentIdOrderByCreatedAtAsc(inc.getId()).stream()
                .filter(c -> "VISIBLE".equals(c.getModerationStatus()))
                .map(c -> Map.<String, Object>of(
                        "id", c.getId(),
                        "authorDisplayLabel", c.getAuthorDisplayLabel(),
                        "content", c.getContent(),
                        "helpfulCount", c.getHelpfulCount(),
                        "spamReportCount", c.getSpamReportCount(),
                        "createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : ""
                ))
                .toList();
        boolean subscribed = caller != null
                && subscriptionRepository.findByIncidentIdAndUserId(inc.getId(), caller.getId()).isPresent();
        return Map.of(
                "incidentId", inc.getId(),
                "subscriberCount", subscriptionRepository.countByIncidentId(inc.getId()),
                "subscribed", subscribed,
                "guidelines", GUIDELINES,
                "comments", comments
        );
    }

    public Map<String, Object> postComment(String incidentId, String rawContent, UserPrincipal caller) {
        Incident inc = findIncident(incidentId);
        String content = rawContent != null ? rawContent.trim() : "";
        if (content.length() < 3 || content.length() > 600) {
            throw new IllegalArgumentException("Comment must be between 3 and 600 characters.");
        }
        if (EMAIL_PATTERN.matcher(content).find() || PHONE_PATTERN.matcher(content).find()) {
            throw new IllegalArgumentException("Please remove personal contact details (emails or phone numbers) from public comments.");
        }

        String shortId = caller.getId() != null && caller.getId().length() >= 4
                ? caller.getId().substring(caller.getId().length() - 4)
                : "user";

        IncidentComment comment = new IncidentComment();
        comment.setCityId(inc.getCityId());
        comment.setIncidentId(inc.getId());
        comment.setAuthorUserId(caller.getId());
        comment.setAuthorDisplayLabel("Citizen #" + shortId);
        comment.setContent(content);
        comment.setModerationStatus("VISIBLE");
        IncidentComment saved = commentRepository.save(comment);

        return Map.of(
                "id", saved.getId(),
                "authorDisplayLabel", saved.getAuthorDisplayLabel(),
                "content", saved.getContent(),
                "helpfulCount", saved.getHelpfulCount(),
                "moderationStatus", saved.getModerationStatus()
        );
    }

    public Map<String, Object> markHelpful(String incidentId, String commentId, UserPrincipal caller) {
        findIncident(incidentId);
        IncidentComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));
        if (!comment.getHelpfulUserIds().contains(caller.getId())) {
            comment.getHelpfulUserIds().add(caller.getId());
            comment.setHelpfulCount(comment.getHelpfulUserIds().size());
            comment = commentRepository.save(comment);
        }
        return Map.of("id", comment.getId(), "helpfulCount", comment.getHelpfulCount());
    }

    public Map<String, Object> flagSpam(String incidentId, String commentId, UserPrincipal caller) {
        findIncident(incidentId);
        IncidentComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));
        if (!comment.getFlaggedUserIds().contains(caller.getId())) {
            comment.getFlaggedUserIds().add(caller.getId());
            comment.setSpamReportCount(comment.getFlaggedUserIds().size());
            if (comment.getSpamReportCount() >= 3 && "VISIBLE".equals(comment.getModerationStatus())) {
                comment.setModerationStatus("FLAGGED");
            }
            comment = commentRepository.save(comment);
        }
        return Map.of(
                "id", comment.getId(),
                "spamReportCount", comment.getSpamReportCount(),
                "moderationStatus", comment.getModerationStatus()
        );
    }

    public Map<String, Object> subscribe(String incidentId, UserPrincipal caller) {
        Incident inc = findIncident(incidentId);
        if (subscriptionRepository.findByIncidentIdAndUserId(inc.getId(), caller.getId()).isEmpty()) {
            IncidentSubscription sub = new IncidentSubscription();
            sub.setCityId(inc.getCityId());
            sub.setIncidentId(inc.getId());
            sub.setUserId(caller.getId());
            subscriptionRepository.save(sub);
        }
        return Map.of("subscribed", true, "subscriberCount", subscriptionRepository.countByIncidentId(inc.getId()));
    }

    public Map<String, Object> unsubscribe(String incidentId, UserPrincipal caller) {
        Incident inc = findIncident(incidentId);
        subscriptionRepository.findByIncidentIdAndUserId(inc.getId(), caller.getId())
                .ifPresent(subscriptionRepository::delete);
        return Map.of("subscribed", false, "subscriberCount", subscriptionRepository.countByIncidentId(inc.getId()));
    }

    public List<IncidentComment> listFlaggedForModeration(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        return effectiveCity == null
                ? commentRepository.findAll().stream().filter(c -> "FLAGGED".equals(c.getModerationStatus())).toList()
                : commentRepository.findByCityIdAndModerationStatusOrderByCreatedAtDesc(effectiveCity, "FLAGGED");
    }

    public IncidentComment moderateComment(String commentId, String moderationStatus, String note, UserPrincipal moderator) {
        IncidentComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));
        cityAccessValidator.assertCanAccessCity(moderator, comment.getCityId());
        String next = moderationStatus != null ? moderationStatus.trim().toUpperCase() : "HIDDEN";
        if (!Set.of("VISIBLE", "FLAGGED", "HIDDEN").contains(next)) {
            throw new IllegalArgumentException("moderationStatus must be VISIBLE, FLAGGED, or HIDDEN.");
        }
        comment.setModerationStatus(next);
        comment.setModeratedBy(moderator.getEmail());
        comment.setModerationNote(note);
        IncidentComment saved = commentRepository.save(comment);
        auditLogService.record(comment.getCityId(), moderator, "COMMENT_MODERATED",
                "IncidentComment", saved.getId(), Map.of("moderationStatus", next));
        return saved;
    }

    private Incident findIncident(String id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + id));
    }
}
