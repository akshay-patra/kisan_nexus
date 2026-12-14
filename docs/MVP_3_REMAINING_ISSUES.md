# MVP-3 Remaining Issues, Risks & Limitations

This file records verified remaining limitations, minor UI polish items, and deferred scope boundaries after completing MVP-3 verification.

---

## 1. Verified Technical Limitations & Schema Notes

1. **PostgreSQL `ddl-auto=validate` Migration Drift (`language_preference_explicit`):**
   - Pure SQL migration replay (`001`–`022`) leaves `users.language_preference_explicit` absent until Hibernate runs with `ddl-auto=update` (Stage 10 entity addition without SQL migration).
   - **Impact:** Local & production deployments work normally under configured `ddl-auto=update`, but strict `ddl-auto=validate` would require adding a column migration `ALTER TABLE users ADD COLUMN IF NOT EXISTS language_preference_explicit BOOLEAN ...`.
2. **Hibernate-Created `products` Timestamps vs `001_reference_products.sql`:**
   - On databases originally initialized via Hibernate (`kisan_nexus`), `products.created_at` and `updated_at` lack SQL `DEFAULT now()`, so `001_reference_products.sql` alone fails unless timestamps are supplied (mitigated in [002_mvp_demo_dataset.sql](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/database/seed/002_mvp_demo_dataset.sql)).
3. **Browser MCP File Injection Restriction:**
   - Chrome DevTools `mcp_chrome_devtools_upload_file` cannot inject files outside MCP workspace roots (`Access denied`), so live drag/pick file upload in Chrome was not executed via MCP automation. Multipart evidence upload and delivery proof storage/download are verified via PostgreSQL integration tests (`Mvp2TransactionWorkflowIntegrationTest`) and live Chrome preview/download (`GET .../images/...`, `GET .../delivery-proof`). Manual file picking in Chrome remains simple to verify interactively with an examiner.
4. **Neon / Remote Production Databases Untested:**
   - Per strict project instructions, migrations `021` and `022` and demo dataset `002` were **NOT** applied to Neon or production Render/Vercel deployments.

---

## 2. Minor Non-Blocking UI Observations

1. **Farmer Smart Matching (`/farmer/matches`) Visibility:**
   - Left accessible under MVP visibility configuration because Buyer Requirements (`Stage 6`) / Requirement fulfillment synchronization (`RequirementFulfillmentService`) was retained in scope. Can be hidden cleanly via [mvpVisibility.ts](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/frontend/src/lib/mvpVisibility.ts) if examiner scope prefers zero matching views.
2. **Buyer Dashboard Refresh Button Label (`Retry`):**
   - [BuyerDashboard.tsx](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/frontend/src/app/buyer/dashboard/BuyerDashboard.tsx#L219-L221) uses the `retry` i18n label (`"Retry"`) as the header reload button tooltip/label even when overview data loads cleanly (`200 OK`). Non-functional cosmetic quirk only.
3. **Non-MVP Farmer Breadcrumbs on Hidden Pages:**
   - Breadcrumbs linking `"Dashboard"` to `/farmer` on deferred hidden Farmer subpages (`buyers/`, `connections/`, `inquiries/`, `matches/`, `requirements/`) were left untouched since those modules are hidden in `DEMO_MVP_MODE` (all 6 core Supply & Harvest routes were fixed to `/farmer/dashboard`).
4. **Demo DB Clean Reset Before Live Viva:**
   - Live browser E2E testing created Listing `#4`, Offer `#2`, and Order `#2` (`KN-2026-4C1FF348`) and approved Listing `#2` (`Tomato`) inside local `kisan_nexus`. Before a fresh examiner demo starting at "pending listing verification", re-reset/re-seed `kisan_nexus` as noted in [MVP_3_DEMO_GUIDE.md](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/docs/MVP_3_DEMO_GUIDE.md).

---

## 3. Deferred Features Preserved (Hidden Under `DEMO_MVP_MODE=true`)

All excluded modules remain completely preserved in backend, frontend, database, and i18n:
- **Farmer hidden routes:** `/farmer/intelligence/*`, `/farmer/earnings`, `/farmer/payments`, `/farmer/settlements`, `/farmer/transactions`, `/farmer/invoices`, `/farmer/refunds`, `/farmer/payout-settings`, `/farmer/dashboard/earnings`, `/farmer/logistics/centres`, `/farmer/buyers`, `/farmer/inquiries`, `/farmer/connections`, `/farmer/messages`, `/farmer/help`, `/farmer/support`, `/farmer/complaints`.
- **Buyer hidden routes:** `/buyer/finance`, `/buyer/supplier-network`, `/buyer/messages`, `/buyer/support` (plus sub-nav intelligence/comparison/tracking shortcuts).
- **Admin hidden routes:** `/admin/users`, `/admin/orders`, `/admin/impact`, `/admin/profile`.
- **FPO Portal (`/fpo/*`):** Deferred beyond the Farmer–Buyer examination MVP.
