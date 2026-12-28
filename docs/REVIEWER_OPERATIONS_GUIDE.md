# GroundTruth AI — Reviewer Operations Guide

**Audience:** Authorized `REVIEWER`, `CITY_ADMIN`, and `PLATFORM_ADMIN` operators  
**Scope:** Incident triage, AI advisory inspection, Evidence Fusion duplicate management, verification, and audit logging.

---

## 1. Core Operational Principles

1. **AI Is Strictly Advisory:** AI triage may propose a category (`ROAD_DAMAGE`, `GARBAGE`, `WATER_LEAKAGE`, `DRAINAGE`, `STREETLIGHT`, `OTHER`, or `UNCERTAIN`), severity, confidence, and candidate duplicates. **AI can never automatically mark an incident `CONFIRMED` / verified or auto-merge citizen reports.**
2. **Respect Uncertainty:** When uploaded imagery is blurry, dark, or ambiguous, expect `UNCERTAIN` and low confidence—request clearer citizen evidence or escalate carefully instead of guessing.
3. **Preserve Every Original Report:** Consolidating duplicate reports through Evidence Fusion never deletes original citizen submissions, photos, or contributor history. All merges can be reversed cleanly.
4. **City-Scoped Isolation:** Reviewers assigned to Hyderabad (`hyd-in`) can only view private evidence and mutate incidents within `hyd-in`. Cross-city access requires explicit `PLATFORM_ADMIN` authorization.

---

## 2. Daily Triage Workflow (`/admin/incidents`)

1. **Open Priority Queue & Incident List (`/admin/incidents`):**
   - Filter by status (`SUBMITTED`, `UNDER_REVIEW`), category, priority band, ward, or search by incident code (`HYD-INC-...`).
   - Note that the Priority Score `(0.40 * Severity) + (0.25 * Corroboration) + (0.20 * Impact) + (0.15 * Evidence Confidence)` is an **internal triage aid**, not an official municipal priority directive.
2. **Inspect Evidence (`/admin/incidents/:id`):**
   - Review the submitted description, photo evidence gallery, coordinate pin on the Leaflet map, and timestamps.
   - Check the **AI Analysis Panel** (if run; if provider is unavailable, trigger manual retry only when needed or review directly from visual evidence).
3. **Communicate Uncertainty & Override Classification When Needed:**
   - Use **Reviewer Override (`PATCH /api/v1/incidents/{id}/review`)** to correct an AI-misclassified category, adjust severity (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`), or record uncertainty notes and reviewer rationale.

---

## 3. Evidence Fusion — Duplicate Review & Merge Reversal

When nearby reports within the configured radius (`DUPLICATE_SEARCH_RADIUS_METERS=300`, window `168` hours) share matching or related signals, candidates appear under **Duplicate Suggestions (`GET /api/v1/incidents/{id}/duplicate-suggestions`)**:

1. **Inspect Similarity Evidence Before Deciding:**
   - Geographic proximity alone **never** proves duplication (two separate issues can exist across the same junction).
   - Compare actual uploaded photographs, descriptions, timestamps, and categories.
2. **Approve or Reject (`POST /api/v1/incidents/{id}/duplicate-suggestions/{suggestionId}/review`):**
   - **Approve & Merge:** Consolidates the candidate into the target incident while preserving original `Report` documents, all `Evidence` records, and attribution links.
   - **Reject:** Marks the suggestion rejected so reviewers do not re-triage the same pair.
3. **Reverse an Incorrect Merge (`POST /api/v1/incidents/{id}/merges/{mergeId}/reverse`):**
   - If two reports are later found to be distinct problems, select **Reverse Merge** with a written reason. All original evidence and lifecycle links are restored and logged to `audit_logs`.

---

## 4. Verification, Department Assignment & Resolution

1. **Manual Verification (`POST /api/v1/incidents/{id}/verify`):**
   - Only mark verified/confirmed (`CONFIRMED`) after inspecting verifiable photo and location evidence. Record concise verification notes.
2. **Department Assignment (`PATCH /api/v1/admin/incidents/{id}/assign`):**
   - Assign incidents only to configured, authorized city departments registered in `Admin -> Users & Departments` (`/admin/users`). Do not invent external municipal handoffs where no authorized integration exists.
3. **Status Updates & Resolution Evidence (`PATCH /api/v1/admin/incidents/{id}/status`):**
   - Advance lifecycle transparently (`SUBMITTED` -> `UNDER_REVIEW` -> `CONFIRMED` -> `ASSIGNED` -> `IN_PROGRESS` -> `RESOLVED` or `REJECTED`).
   - When marking `RESOLVED`, upload/reference verifiable resolution photo evidence (`POST /api/v1/admin/incidents/{id}/resolution-evidence`) whenever available.
4. **Audit Integrity (`/admin/audit-logs`):**
   - Every role change, verification, status transition, department assignment, duplicate merge, and merge reversal appends an immutable audit record containing actor ID, role, city ID, action, timestamp, and notes.
