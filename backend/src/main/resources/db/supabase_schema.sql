-- GroundTruth AI - Supabase PostgreSQL Schema
-- All 25 operational tables migrated from MongoDB Atlas to PostgreSQL 17.
-- Row Level Security (RLS) is enabled and direct anon/authenticated PostgREST access
-- is revoked so all citizen/authority/admin operations pass through Spring Boot RBAC & city isolation.

CREATE EXTENSION IF NOT EXISTS postgis WITH SCHEMA extensions;

CREATE TABLE IF NOT EXISTS public.users (
    id VARCHAR(64) PRIMARY KEY,
    full_name VARCHAR(255),
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255),
    phone VARCHAR(64),
    role VARCHAR(64) NOT NULL DEFAULT 'CITIZEN',
    city_id VARCHAR(64),
    preferred_language VARCHAR(32) NOT NULL DEFAULT 'en',
    privacy_consent_at TIMESTAMPTZ,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_users_city_id ON public.users (city_id);

CREATE TABLE IF NOT EXISTS public.cities (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255),
    state VARCHAR(255),
    country VARCHAR(128),
    incident_prefix VARCHAR(32),
    default_language VARCHAR(32) NOT NULL DEFAULT 'en',
    supported_languages JSONB NOT NULL DEFAULT '[]'::jsonb,
    enabled_categories JSONB NOT NULL DEFAULT '[]'::jsonb,
    pilot_active BOOLEAN NOT NULL DEFAULT TRUE,
    center_lng DOUBLE PRECISION,
    center_lat DOUBLE PRECISION,
    default_zoom INTEGER NOT NULL DEFAULT 12,
    bounding_box JSONB NOT NULL DEFAULT '[]'::jsonb,
    boundary_geo_json JSONB,
    boundary_source TEXT,
    reporting_instructions TEXT,
    retention_days INTEGER NOT NULL DEFAULT 365,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS public.wards (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64) NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(255),
    zone VARCHAR(255),
    center_lng DOUBLE PRECISION,
    center_lat DOUBLE PRECISION,
    boundary_geo_json JSONB,
    boundary_source TEXT,
    created_at TIMESTAMPTZ,
    CONSTRAINT uq_wards_city_code UNIQUE (city_id, code)
);
CREATE INDEX IF NOT EXISTS idx_wards_city_id ON public.wards (city_id);

CREATE TABLE IF NOT EXISTS public.departments (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64) NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(255),
    contact_email VARCHAR(255),
    handled_categories JSONB NOT NULL DEFAULT '[]'::jsonb,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ,
    CONSTRAINT uq_departments_city_code UNIQUE (city_id, code)
);
CREATE INDEX IF NOT EXISTS idx_departments_city_id ON public.departments (city_id);

CREATE TABLE IF NOT EXISTS public.incidents (
    id VARCHAR(64) PRIMARY KEY,
    incident_code VARCHAR(64) NOT NULL UNIQUE,
    city_id VARCHAR(64) NOT NULL,
    ward_id VARCHAR(64),
    department_id VARCHAR(64),
    assigned_reviewer_id VARCHAR(64),
    assigned_reviewer_email VARCHAR(255),
    category VARCHAR(64),
    ai_category VARCHAR(64),
    title VARCHAR(500),
    summary TEXT,
    status VARCHAR(64) NOT NULL DEFAULT 'SUBMITTED',
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    priority_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    priority_breakdown JSONB NOT NULL DEFAULT '{}'::jsonb,
    location_lng DOUBLE PRECISION,
    location_lat DOUBLE PRECISION,
    report_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    contributor_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    fusion_history JSONB NOT NULL DEFAULT '[]'::jsonb,
    report_count INTEGER NOT NULL DEFAULT 1,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    verified_by VARCHAR(255),
    verified_at TIMESTAMPTZ,
    verification_note TEXT,
    internal_notes JSONB NOT NULL DEFAULT '[]'::jsonb,
    merged_into_incident_id VARCHAR(64),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_incidents_city_status_created ON public.incidents (city_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_incidents_city_lat_lng ON public.incidents (city_id, location_lat, location_lng)
    WHERE merged_into_incident_id IS NULL;

CREATE TABLE IF NOT EXISTS public.reports (
    id VARCHAR(64) PRIMARY KEY,
    reference_code VARCHAR(64) NOT NULL UNIQUE,
    city_id VARCHAR(64) NOT NULL,
    ward_id VARCHAR(64),
    reporter_id VARCHAR(64),
    reporter_email VARCHAR(255),
    incident_id VARCHAR(64),
    original_incident_id VARCHAR(64),
    category VARCHAR(64),
    ai_category VARCHAR(64),
    ai_analysis_id VARCHAR(64),
    description TEXT,
    address_label VARCHAR(500),
    image_url TEXT,
    image_content_type VARCHAR(128),
    location_lng DOUBLE PRECISION,
    location_lat DOUBLE PRECISION,
    evidence_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    status VARCHAR(64) NOT NULL DEFAULT 'SUBMITTED',
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_reports_city_status_created ON public.reports (city_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reports_reporter_created ON public.reports (reporter_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reports_incident_id ON public.reports (incident_id);
CREATE INDEX IF NOT EXISTS idx_reports_city_lat_lng ON public.reports (city_id, location_lat, location_lng);

CREATE TABLE IF NOT EXISTS public.evidence (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    report_id VARCHAR(64),
    incident_id VARCHAR(64),
    uploader_id VARCHAR(64),
    url TEXT,
    sanitized_filename VARCHAR(255),
    original_filename VARCHAR(255),
    content_type VARCHAR(128),
    size_bytes BIGINT NOT NULL DEFAULT 0,
    sha256_hash VARCHAR(128),
    evidence_type VARCHAR(64) NOT NULL DEFAULT 'CITIZEN_PHOTO',
    caption TEXT,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    uploaded_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_evidence_incident ON public.evidence (incident_id, uploaded_at DESC);
CREATE INDEX IF NOT EXISTS idx_evidence_report ON public.evidence (report_id, uploaded_at DESC);
CREATE INDEX IF NOT EXISTS idx_evidence_city ON public.evidence (city_id);

CREATE TABLE IF NOT EXISTS public.incident_updates (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    incident_id VARCHAR(64),
    status VARCHAR(64),
    note TEXT,
    actor_id VARCHAR(64),
    actor_name VARCHAR(255),
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_incident_updates_incident ON public.incident_updates (incident_id, created_at ASC);

CREATE TABLE IF NOT EXISTS public.notifications (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    user_id VARCHAR(64),
    title VARCHAR(255),
    message TEXT,
    incident_id VARCHAR(64),
    report_id VARCHAR(64),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON public.notifications (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.ai_analyses (
    id VARCHAR(64) PRIMARY KEY,
    report_id VARCHAR(64),
    incident_id VARCHAR(64),
    city_id VARCHAR(64),
    provider VARCHAR(128),
    model VARCHAR(128),
    status VARCHAR(64),
    civic_issue BOOLEAN NOT NULL DEFAULT FALSE,
    category VARCHAR(64),
    description TEXT,
    severity VARCHAR(64),
    confidence DOUBLE PRECISION NOT NULL DEFAULT 0,
    visible_evidence JSONB NOT NULL DEFAULT '[]'::jsonb,
    uncertainties JSONB NOT NULL DEFAULT '[]'::jsonb,
    suggested_actions JSONB NOT NULL DEFAULT '[]'::jsonb,
    error_message TEXT,
    estimated_cost_usd DOUBLE PRECISION NOT NULL DEFAULT 0,
    latency_ms BIGINT NOT NULL DEFAULT 0,
    analyzed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_ai_analyses_city_cat ON public.ai_analyses (city_id, category);
CREATE INDEX IF NOT EXISTS idx_ai_analyses_report ON public.ai_analyses (report_id);
CREATE INDEX IF NOT EXISTS idx_ai_analyses_incident ON public.ai_analyses (incident_id);

CREATE TABLE IF NOT EXISTS public.duplicate_suggestions (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    target_incident_id VARCHAR(64),
    target_incident_code VARCHAR(64),
    candidate_incident_id VARCHAR(64),
    candidate_incident_code VARCHAR(64),
    source_report_id VARCHAR(64),
    source_report_reference_code VARCHAR(64),
    candidate_report_id VARCHAR(64),
    candidate_report_reference_code VARCHAR(64),
    similarity_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    distance_meters DOUBLE PRECISION NOT NULL DEFAULT 0,
    matching_category BOOLEAN NOT NULL DEFAULT FALSE,
    category VARCHAR(64),
    image_similarity_score DOUBLE PRECISION,
    description_similarity_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    time_proximity_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    similarity_reasons JSONB NOT NULL DEFAULT '[]'::jsonb,
    original_report_references JSONB NOT NULL DEFAULT '[]'::jsonb,
    status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
    reviewed_by VARCHAR(255),
    review_note TEXT,
    reviewed_at TIMESTAMPTZ,
    reversed_by VARCHAR(255),
    reversal_note TEXT,
    reversed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_dup_target_status ON public.duplicate_suggestions (target_incident_id, status);
CREATE INDEX IF NOT EXISTS idx_dup_city ON public.duplicate_suggestions (city_id);

CREATE TABLE IF NOT EXISTS public.incident_reviews (
    id VARCHAR(64) PRIMARY KEY,
    incident_id VARCHAR(64),
    city_id VARCHAR(64),
    reviewer_id VARCHAR(64),
    reviewer_email VARCHAR(255),
    reviewer_role VARCHAR(64),
    action_type VARCHAR(64),
    previous_category VARCHAR(64),
    updated_category VARCHAR(64),
    previous_severity VARCHAR(64),
    updated_severity VARCHAR(64),
    previous_priority_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    updated_priority_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    verified_decision BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT,
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_reviews_incident ON public.incident_reviews (incident_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reviews_city ON public.incident_reviews (city_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.audit_logs (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    actor_id VARCHAR(64),
    actor_email VARCHAR(255),
    actor_role VARCHAR(64),
    action VARCHAR(128),
    target_type VARCHAR(64),
    target_id VARCHAR(64),
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_audit_city_created ON public.audit_logs (city_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_target ON public.audit_logs (target_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.community_feedback (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    incident_id VARCHAR(64),
    report_id VARCHAR(64),
    user_id VARCHAR(64),
    feedback_type VARCHAR(64) NOT NULL DEFAULT 'EXPERIENCE_RATING',
    rating INTEGER,
    resolved_to_satisfaction BOOLEAN NOT NULL DEFAULT FALSE,
    comment TEXT,
    admin_status VARCHAR(64) NOT NULL DEFAULT 'OPEN',
    admin_response TEXT,
    reviewed_by VARCHAR(255),
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_feedback_city ON public.community_feedback (city_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_feedback_incident ON public.community_feedback (incident_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_feedback_user ON public.community_feedback (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.privacy_requests (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64),
    city_id VARCHAR(64),
    request_type VARCHAR(64),
    target_record_id VARCHAR(64),
    details TEXT,
    status VARCHAR(64) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_privacy_requests_user ON public.privacy_requests (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.pilot_campaigns (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    name VARCHAR(255),
    description TEXT,
    start_date TIMESTAMPTZ,
    end_date TIMESTAMPTZ,
    registration_open BOOLEAN NOT NULL DEFAULT TRUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    participating_ward_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    invited_emails JSONB NOT NULL DEFAULT '[]'::jsonb,
    assigned_reviewer_emails JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_by VARCHAR(255),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_pilot_campaigns_city ON public.pilot_campaigns (city_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.improvement_tasks (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    source_feedback_id VARCHAR(64),
    title VARCHAR(255),
    description TEXT,
    item_type VARCHAR(64),
    priority VARCHAR(32),
    status VARCHAR(64) NOT NULL DEFAULT 'OPEN',
    assigned_owner VARCHAR(255),
    change_history JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_improvement_tasks_city ON public.improvement_tasks (city_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.partner_organizations (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    name VARCHAR(255),
    partner_type VARCHAR(64),
    description TEXT,
    contact_email VARCHAR(255),
    website VARCHAR(500),
    owner_user_id VARCHAR(64),
    approval_status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
    approved_by VARCHAR(255),
    approved_at TIMESTAMPTZ,
    permissions JSONB NOT NULL DEFAULT '[]'::jsonb,
    plan_tier VARCHAR(64) NOT NULL DEFAULT 'COMMUNITY',
    subscription_status VARCHAR(64) NOT NULL DEFAULT 'INACTIVE_UNCONFIGURED',
    monthly_api_quota INTEGER NOT NULL DEFAULT 500,
    current_api_usage INTEGER NOT NULL DEFAULT 0,
    activity_history JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_partner_org_city ON public.partner_organizations (city_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_partner_org_owner ON public.partner_organizations (owner_user_id);

CREATE TABLE IF NOT EXISTS public.volunteer_profiles (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) UNIQUE,
    city_id VARCHAR(64),
    alias VARCHAR(128),
    preferred_ward_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    interests JSONB NOT NULL DEFAULT '[]'::jsonb,
    skills JSONB NOT NULL DEFAULT '[]'::jsonb,
    status VARCHAR(64) NOT NULL DEFAULT 'ACTIVE',
    suspension_reason TEXT,
    misconduct_report_count INTEGER NOT NULL DEFAULT 0,
    contributions_count INTEGER NOT NULL DEFAULT 0,
    activity_history JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_volunteer_profiles_city ON public.volunteer_profiles (city_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.volunteer_tasks (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    ward_id VARCHAR(64),
    incident_id VARCHAR(64),
    title VARCHAR(255),
    description TEXT,
    assigned_volunteer_id VARCHAR(64),
    status VARCHAR(64) NOT NULL DEFAULT 'OPEN',
    observation_note TEXT,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_volunteer_tasks_city ON public.volunteer_tasks (city_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.incident_comments (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    incident_id VARCHAR(64),
    author_user_id VARCHAR(64),
    author_display_label VARCHAR(128),
    content TEXT,
    helpful_count INTEGER NOT NULL DEFAULT 0,
    helpful_user_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    spam_report_count INTEGER NOT NULL DEFAULT 0,
    flagged_user_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    moderation_status VARCHAR(64) NOT NULL DEFAULT 'VISIBLE',
    moderated_by VARCHAR(255),
    moderation_note TEXT,
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_incident_comments_incident ON public.incident_comments (incident_id, created_at ASC);

CREATE TABLE IF NOT EXISTS public.incident_subscriptions (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    incident_id VARCHAR(64),
    user_id VARCHAR(64),
    created_at TIMESTAMPTZ,
    CONSTRAINT uq_incident_sub_user UNIQUE (incident_id, user_id)
);

CREATE TABLE IF NOT EXISTS public.developer_api_keys (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    organization_id VARCHAR(64),
    label VARCHAR(255),
    key_prefix VARCHAR(32),
    key_hash VARCHAR(128),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by VARCHAR(255),
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_dev_api_keys_city ON public.developer_api_keys (city_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.webhook_subscriptions (
    id VARCHAR(64) PRIMARY KEY,
    city_id VARCHAR(64),
    organization_id VARCHAR(64),
    target_url TEXT,
    events JSONB NOT NULL DEFAULT '[]'::jsonb,
    status VARCHAR(64) NOT NULL DEFAULT 'DISABLED_UNTIL_APPROVED',
    created_by VARCHAR(255),
    created_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_webhooks_city ON public.webhook_subscriptions (city_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.roadmap_items (
    id VARCHAR(64) PRIMARY KEY,
    category VARCHAR(64),
    title VARCHAR(255),
    summary TEXT,
    target_version VARCHAR(64),
    release_notes TEXT,
    public_visible BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by VARCHAR(255),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_roadmap_visible ON public.roadmap_items (public_visible, updated_at DESC);

-- Enable Row Level Security across all exposed public tables and revoke PostgREST Data API access
-- so all traffic enforces Spring Boot authentication, RBAC, and city-level isolation.
DO $$
DECLARE
    tbl text;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'users','cities','wards','departments','incidents','reports','evidence',
        'incident_updates','notifications','ai_analyses','duplicate_suggestions',
        'incident_reviews','audit_logs','community_feedback','privacy_requests',
        'pilot_campaigns','improvement_tasks','partner_organizations',
        'volunteer_profiles','volunteer_tasks','incident_comments',
        'incident_subscriptions','developer_api_keys','webhook_subscriptions','roadmap_items'
    ]
    LOOP
        EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY;', tbl);
        EXECUTE format('REVOKE ALL ON TABLE public.%I FROM anon, authenticated;', tbl);
    END LOOP;
END $$;
