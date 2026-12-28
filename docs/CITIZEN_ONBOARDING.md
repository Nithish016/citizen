# GroundTruth AI — Citizen Onboarding Guide

**Tagline:** *From Citizen Voices to Verified Ground Reality.*  
**Pilot Launch City:** Hyderabad, Telangana, India

---

## 1. What GroundTruth AI Is (and Is Not)

GroundTruth AI is an independent web platform that helps Hyderabad residents document local infrastructure problems—such as potholes, garbage accumulation, water leaks, blocked drains, and broken streetlights—using geotagged photos and structured descriptions.

> **Important Official-Channel Notice:**  
> GroundTruth AI is an independent civic intelligence platform. Submitting an issue here **does not automatically register an official GHMC or government municipal complaint**. For urgent life-safety emergencies (downed power lines, fire, medical hazards) dial **112**, and for official municipal grievance registration use official government channels directly.

---

## 2. Privacy & Data Protection Safeguards

- **Minimal Account Details:** Only basic account credentials are needed to register—no Aadhaar, PAN, or identity documents are required.
- **Automatic EXIF Stripping:** Embedded camera metadata (device serials, embedded EXIF GPS headers) is stripped from uploaded images during processing.
- **Public Map Privacy:** Public incident maps and feeds never expose your email address, phone number, or private raw uploads. Sensitive coordinates can be displayed at an approximate neighborhood precision publicly.
- **Correction & Erasure Rights:** Signed-in citizens can request data correction/deletion on the **Transparency (`/transparency`)** page or delete their account from **Profile & Settings (`/citizen/profile`)**.

---

## 3. Step-by-Step: Creating Your Account & Selecting Language

1. Open the GroundTruth AI web app (`https://<your-domain>`).
2. Use the top bar language selector to switch between **English** and **Telugu** (or other supported Indian regional languages).
3. Go to **Register (`/register`)**, provide your display name, email, and strong password, select **Hyderabad (`hyd-in`)**, and sign in at `/login`.

---

## 4. Submitting Your First Civic Issue (`/citizen/report`)

1. **Choose a Category:** Potholes / Damaged Roads, Garbage Accumulation, Water Leakage, Blocked Drainage, Broken Streetlights, or Other.
2. **Write a Clear Description (minimum 15 characters):** Describe what is broken, approximate landmarks, and safety impact (e.g., flooded lane near school crossing). Avoid photographing bystanders' faces or private interiors.
3. **Upload a Photo Evidence Image:** Preview your image directly in the browser before submitting.
4. **Set Location (GPS or Manual Pin):**
   - Click **Use Current GPS** if browser location permission is granted, **or**
   - If GPS permission is denied or you are reporting later from memory, simply **click or drag the pin directly on the interactive Hyderabad map** to the exact street spot.
5. **Submit & Save Reference ID:** After submission, note your unique reference code (for example `HYD-RPT-...`) to track progress.

---

## 5. Tracking Reports, Adding Evidence & Giving Feedback

- **My Reports (`/citizen/reports`):** Filter your submitted issues by lifecycle status (`SUBMITTED` -> `UNDER_REVIEW` -> `CONFIRMED` -> `ASSIGNED` -> `IN_PROGRESS` -> `RESOLVED` or `REJECTED`).
- **Incident Details (`/incidents/:id`):** View status history, AI advisory summary (if enabled), and attach **additional supporting evidence photos** if conditions change over time.
- **Nearby Incidents (`/nearby`):** Discover already-reported civic issues near you so your evidence can corroborate an existing problem instead of duplicating effort.
- **Notifications (`/citizen/notifications`):** Monitor updates when human reviewers inspect or update your report.
- **Citizen Feedback (`/citizen/feedback`):** Report misclassified categories, wrong map pins, duplicates, bugs, or usability suggestions directly to pilot administrators.
