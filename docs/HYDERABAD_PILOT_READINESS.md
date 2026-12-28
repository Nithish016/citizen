# GroundTruth AI — Hyderabad Pilot Readiness Assessment

**Initial City Profile:** `cityId = "hyd-in"`, Name = `Hyderabad`, State = `Telangana`, Country = `India`, Prefix = `HYD`, Center = `[78.4867, 17.3850]` (`[lng, lat]`), Bounding Box = `[78.20, 17.20, 78.70, 17.60]`, Languages = `["en", "te", "hi"]`.

---

## 1. Software & Process Readiness (Implemented)

- **Citizen Onboarding & Official-Channel Clarity:** `/onboarding`, `/transparency`, and [CITIZEN_ONBOARDING.md](file:///c:/Users/gubba/Downloads/citizen%20app/docs/CITIZEN_ONBOARDING.md) guide citizens through EN/TE registration (no government ID required), GPS fallback to manual map pin placement, report tracking, supporting evidence, and clear disclosure that GroundTruth AI is independent from GHMC.
- **Reviewer Workflow & Evidence Fusion:** `/admin/incidents` and `/admin/incidents/:id` enforce manual evidence verification, uncertainty disclosure, reversible Evidence Fusion merges, and immutable `audit_logs` ([REVIEWER_OPERATIONS_GUIDE.md](file:///c:/Users/gubba/Downloads/citizen%20app/docs/REVIEWER_OPERATIONS_GUIDE.md)).
- **Feedback, Pilot Ops & Evaluation:** `/citizen/feedback`, `/admin/pilot`, and `/admin/pilot-evaluation` calculate real metrics cleanly from database records and return `NOT ENOUGH DATA` without fabrication when pilot history is empty.

---

## 2. Operational Prerequisites Still Pending Before Opening Pilot Traffic

1. **Provision Verified Hyderabad Ward & Department Datasets:** `HYD_WARDS_COUNT=0` locally; upload verified ward boundaries/codes and approved department directories via Admin before launching ward-scoped campaigns. (Do not invent ward geometries or municipal contacts.)
2. **Assign Live Hyderabad Reviewers & City Admins:** Provision authorized operator accounts (`REVIEWER`, `CITY_ADMIN` scoped to `hyd-in`).
3. **Obtain Legal Counsel Approval:** Approve Draft Privacy Policy & Draft Terms of Use under Indian DPDP Act, 2023.
4. **Provision Live Supabase PostgreSQL + Hosting + Policy-Compliant Map Tiles:** Complete live deployment and smoke verification (`PRODUCTION_SMOKE_TESTS.md`).
