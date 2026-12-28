package com.groundtruth.dto;

import com.groundtruth.model.AICategory;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.SeverityLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public final class ReviewDtos {

    private ReviewDtos() {}

    public record DuplicateReviewRequest(
            @NotBlank(message = "Decision is required (ACCEPT or REJECT)")
            @Pattern(regexp = "(?i)ACCEPT|REJECT", message = "Decision must be ACCEPT or REJECT")
            String decision,
            String note
    ) {}

    public record ReverseMergeRequest(
            String reason
    ) {}

    public record VerifyIncidentRequest(
            Boolean verified,
            String note
    ) {}

    public record ReviewerOverrideRequest(
            AICategory correctedCategory,
            SeverityLevel adjustedSeverity,
            Double adjustedPriorityScore,
            IncidentStatus status,
            String departmentId,
            String notes,
            String internalNote
    ) {
        public ReviewerOverrideRequest(
                AICategory correctedCategory,
                SeverityLevel adjustedSeverity,
                Double adjustedPriorityScore,
                IncidentStatus status,
                String departmentId,
                String notes) {
            this(correctedCategory, adjustedSeverity, adjustedPriorityScore, status, departmentId, notes, null);
        }
    }

    public record StatusUpdateRequest(
            IncidentStatus status,
            String note,
            String internalNote
    ) {}

    public record AssignDepartmentRequest(
            @NotBlank(message = "Department ID is required")
            String departmentId
    ) {}

    public record AssignReviewerRequest(
            @NotBlank(message = "Reviewer email or ID is required")
            String reviewerIdentifier
    ) {}
}
