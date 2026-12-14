# MVP-3 Examiner Demonstration Guide

This guide documents how to run the focused **Farmer–Buyer–Admin Examination MVP** locally against PostgreSQL 18 without modifying production or Neon databases.

---

## 1. Local Demo Accounts & Credentials

- **Demo Admin:** Mobile `+919000000001` | Email `demo.admin@kisannexus.local` (`Vikram Kulkarni (Demo Admin)`)
- **Demo Farmer:** Mobile `+919000000002` | Email `demo.farmer@kisannexus.local` (`Ramesh Patil (Demo Farmer)`)
- **Demo Buyer:** Mobile `+919000000003` | Email `demo.buyer@kisannexus.local` (`Anil Deshmukh (Demo Buyer)`)
- **Demo Passwords:** Stored strictly out of version control in gitignored [DEMO_CREDENTIALS.local.md](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/docs/DEMO_CREDENTIALS.local.md). Never commit passwords, tokens, or `.env` secrets to Git.

---

## 2. Deterministic Dataset Contents

Applied via [002_mvp_demo_dataset.sql](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/database/seed/002_mvp_demo_dataset.sql) (plus private demo JPEGs in `backend/uploads/private/demo/`):
1. **Verified Available Supply:** `Onion` (`Nashik Red`, Plot `DEMO-SUPPLY-ONION-01`, `1000 KG`, `₹28/KG`, `AVAILABLE`, `EVIDENCE_ACCEPTED`, `PASSED`).
2. **Supply Awaiting Admin Verification:** `Tomato` (`Hybrid Roma`, Plot `DEMO-SUPPLY-TOMATO-02`, `500 KG`, `₹35/KG`, `PENDING_VERIFICATION`, `EVIDENCE_SUBMITTED`) with GPS & JPEG evidence (`tomato-pending.jpg`).
3. **Completed Reference Transaction:** `Potato` (`Kufri Jyoti`, Plot `DEMO-SUPPLY-POTATO-03`, `500 KG`) linked to `Order KN-DEMO-2026-0001` (`200 KG @ ₹22 = ₹4,400`, `COMPLETED`, tracking `TRK-DEMO-2026-0001`, delivery proof `delivery-proof-demo.jpg`).

*(Note: After E2E validation, local `kisan_nexus` also contains E2E Order `KN-2026-4C1FF348` and Listing `#4`. Before presenting live to an examiner, reset the demo listings/orders cleanly if you want `Tomato` back in `PENDING_VERIFICATION` and `Onion` at `1000 KG`, then re-run `002_mvp_demo_dataset.sql`.)*

---

## 3. Starting the Application Locally

### A. Backend (Spring Boot on Port `8080`, Local PostgreSQL)
Run from `backend/`:
```powershell
Get-Content '.env' | ForEach-Object {
  if ($_ -match '^([^#=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
  }
}
$env:REFRESH_COOKIE_SECURE = 'false'
& 'C:\Program Files\Java\jdk-25.0.4.1\bin\java.exe' -jar 'target\backend-0.0.1-SNAPSHOT.jar'
```
*(Important: `REFRESH_COOKIE_SECURE=false` is needed for local HTTP `http://localhost:3000`; keep `true` on HTTPS deployments.)*

### B. Frontend (Next.js on Port `3000`, Focused MVP Mode)
Run from `frontend/`:
```powershell
$env:BACKEND_API_URL = 'http://localhost:8080'
$env:NEXT_PUBLIC_DEMO_MVP_MODE = 'true'
npm run build
npm run start
```
Open `http://localhost:3000/login` in Chrome.

---

## 4. Restoring Full Platform Navigation After Examination

All deferred backend endpoints, frontend pages, and i18n keys remain intact. To restore all hidden portals/modules in the UI, set:
```powershell
$env:NEXT_PUBLIC_DEMO_MVP_MODE = 'false'
```
and rebuild/restart the frontend (`frontend/src/lib/mvpVisibility.ts`).

---

## 5. Step-by-Step Examiner Walkthrough

1. **Farmer (`+919000000002`):** Open `/farmer/dashboard` (observe consistent `KN-DEMO-2026-0001` metrics and clean sidebar). Create a new listing under `/farmer/supply/add` and submit it so it enters `PENDING_VERIFICATION` (or inspect seeded `Tomato` awaiting verification).
2. **Admin (`+919000000001`):** Open `/admin/listings`, inspect the pending listing's geotagged photo evidence preview, and click **Approve** (`EVIDENCE_ACCEPTED`, `PASSED`). Status transitions to `AVAILABLE`.
3. **Buyer (`+919000000003`):** Open `/buyer/marketplace`, search/filter verified listings, open `Onion` (`Nashik Red`), and submit an **Offer** (e.g., `100 KG @ ₹26/KG`).
4. **Negotiation & Order Creation:** Log in as **Farmer** -> `/farmer/bids` -> **Counteroffer** at `₹27/KG`. Log back in as **Buyer** -> `/buyer/offers` -> **Accept** counteroffer -> Order is created (`CONFIRMED`) and Onion stock is atomically reserved (`100 KG` deducted).
5. **Fulfilment & Proof (`Farmer`):** Open `/farmer/orders/[id]` -> advance to `PREPARING` / `READY_FOR_PICKUP` -> schedule pickup (`PICKUP_SCHEDULED`) -> record `PICKED_UP` and `IN_TRANSIT` milestones -> verify Buyer sees tracking (`TRK-...`) and cannot prematurely confirm receipt -> Farmer marks `DELIVERED` and uploads proof.
6. **Delivery Confirmation & Sync (`Buyer` & `Farmer`):** Buyer opens `/buyer/orders/[id]`, views/downloads proof, and clicks **Confirm delivery & complete order** -> `COMPLETED`. Verify both `/buyer/dashboard` and `/farmer/dashboard` reflect identical completed totals and statuses.
