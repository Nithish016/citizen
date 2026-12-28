# GroundTruth AI — MongoDB Atlas Configuration Guide

## 1. Create a Production Atlas Cluster
1. Sign in to [MongoDB Atlas](https://cloud.mongodb.com/).
2. Create a cluster in the `ap-south-1` (Mumbai) region for lowest latency to Hyderabad, India.
3. For production workloads, choose an **M10+** dedicated cluster with **Cloud Backup + Point-in-Time Recovery** enabled.

## 2. Restricted Database User & Network Security
1. Under **Database Access**, create a dedicated user (e.g., `groundtruth_app`) with **Built-in Role: `readWrite`** scoped strictly to the `groundtruth_prod` (or `groundtruth_ai`) database — do not grant `atlasAdmin` or `dbAdminAnyDatabase`.
2. Under **Network Access**, allowlist only your managed backend's static outbound IP addresses (on Render) or configure PrivateLink / VPC peering. Never leave `0.0.0.0/0` enabled in production.
3. Click **Connect -> Drivers -> Java** and copy the SRV connection string.

## 3. Configure Environment Variable
Set `MONGODB_URI` in your backend host environment (Render / local shell — never commit `.env` to Git):

```env
MONGODB_URI=mongodb+srv://<username>:<password>@<cluster>.mongodb.net/groundtruth_prod?retryWrites=true&w=majority
```

## 4. Collections & GeoJSON 2dsphere Indexes
All geospatial models (`cities`, `wards`, `reports`, `incidents`) store GeoJSON `Point` coordinates in `[longitude, latitude]` order.
When `MONGODB_URI` is configured, `MongoIndexInitializer` verifies all indexes at startup, including:
- `users`: unique `email`, `cityId`
- `cities`: unique `cityId`, `2dsphere` `center`
- `wards`: compound unique `{ cityId: 1, code: 1 }`, `2dsphere` `center`
- `departments`: compound unique `{ cityId: 1, code: 1 }`
- `reports`: unique `referenceCode`, `cityId`, `reporterId`, `incidentId`, `2dsphere` `location`
- `incidents`: unique `incidentCode`, `cityId`, `status`, `2dsphere` `location`
- `ai_analyses`, `duplicate_suggestions`, `incident_reviews`, `notifications`, `audit_logs`
