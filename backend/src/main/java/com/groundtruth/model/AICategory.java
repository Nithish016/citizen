package com.groundtruth.model;

public enum AICategory {
    ROAD_DAMAGE,
    GARBAGE,
    WATER_LEAKAGE,
    DRAINAGE,
    STREETLIGHT,
    OTHER,
    UNCERTAIN;

    public static AICategory fromIssueCategory(IssueCategory issueCategory) {
        if (issueCategory == null) {
            return OTHER;
        }
        return switch (issueCategory) {
            case POTHOLE_ROAD -> ROAD_DAMAGE;
            case GARBAGE -> GARBAGE;
            case WATER_LEAKAGE -> WATER_LEAKAGE;
            case BLOCKED_DRAINAGE -> DRAINAGE;
            case BROKEN_STREETLIGHT -> STREETLIGHT;
            case OTHER_INFRASTRUCTURE -> OTHER;
        };
    }

    public IssueCategory toIssueCategory() {
        return switch (this) {
            case ROAD_DAMAGE -> IssueCategory.POTHOLE_ROAD;
            case GARBAGE -> IssueCategory.GARBAGE;
            case WATER_LEAKAGE -> IssueCategory.WATER_LEAKAGE;
            case DRAINAGE -> IssueCategory.BLOCKED_DRAINAGE;
            case STREETLIGHT -> IssueCategory.BROKEN_STREETLIGHT;
            case OTHER, UNCERTAIN -> IssueCategory.OTHER_INFRASTRUCTURE;
        };
    }
}
