# Kisan Nexus — User Portal Guide (Farmer, Buyer, FPO & Admin)

This guide explains how each role uses Kisan Nexus after signing in at `/login` or creating an account at `/register`.

---

## 1. Farmer Portal (`/farmer/dashboard`)

- **Onboarding & Profile (`/farmer/profile`, `/farmer/farms`, `/farmer/crops`, `/farmer/documents`):**
  - Complete personal and address details, register farm plots (area, soil, irrigation), record seasonal crop cycles, and upload verification documents.
- **Verified Harvest & Supplies (`/farmer/harvest`, `/farmer/supply/add`, `/farmer/supply`):**
  - Capture harvest photos in-app with GPS & timestamp verification, then publish crop supplies linked to your farm and crop records.
- **Buyer Discovery & Smart Matching (`/farmer/buyers`, `/farmer/requirements`, `/farmer/matches`, `/farmer/inquiries`):**
  - Browse verified buyers and active purchase requirements, inspect transparent compatibility scores in Smart Matching, and send inquiries.
- **Bids, Negotiations & Orders (`/farmer/bids`, `/farmer/negotiations`, `/farmer/orders`, `/farmer/logistics`):**
  - Review buyer offers, counter-offer on price/quantity, confirm orders, update preparation/pickup milestones, and track deliveries or raise delivery issues.
- **Finance (`/farmer/earnings`, `/farmer/payments`, `/farmer/settlements`, `/farmer/invoices`):**
  - Monitor realized vs. pending earnings, track settlement payouts, and review transaction records and invoices.
  - *Note:* Live payment gateway transfers depend on configured gateway credentials on the deployed environment.
- **Support, Messages & Language (`/farmer/notifications`, `/farmer/messages`, `/farmer/support`, `/farmer/complaints`, `/farmer/settings`):**
  - Message buyers, raise support tickets or complaints, manage notification/privacy settings, switch between **English**, **Hindi (हिन्दी)**, and **Marathi (मराठी)**, and manage active sessions under `/farmer/security`.

---

## 2. Buyer Portal (`/buyer/dashboard`)

- **Dashboard Overview (`/buyer/dashboard`):** View live active requirements, recent orders, and buyer payment summaries.
- **Marketplace Discovery (`/buyer/marketplace`):** Search verified farmer produce listings and initiate inquiries or bids.
- **Requirements & Orders (`/buyer/requirements`, `/buyer/requirements/create`, `/buyer/orders`):** Post crop purchase requirements (quantity, target price, delivery terms) and track confirmed orders through delivery.
- **Business Profile (`/buyer/profile`):** Maintain company/business details and verification status.

---

## 3. FPO Portal — Model C Hybrid Network (`/fpo/dashboard`)

- **Organization Workspace (`/fpo/dashboard`, `/fpo/farmers`, `/fpo/aggregation`):** Manage private FPO member rosters and produce aggregations (data stays strictly isolated to active members of your FPO).
- **Hybrid Network Discovery (`/fpo/dashboard`):**
  - **Discover Network FPOs:** View other registered FPOs (`location`, `operatingArea`, verification status).
  - **Collaborations:** Send bilateral collaboration requests, accept/reject incoming invitations (partner FPO Admin only), or revoke active collaborations at any time.
  - **Shared Opportunities:** Publish procurement or supply opportunities scoped to `PRIVATE`, `COLLABORATORS_ONLY`, or `PUBLIC_NETWORK`. Revoking a collaboration immediately ends partner visibility into `COLLABORATORS_ONLY` opportunities.

---

## 4. Admin Portal (`/admin/dashboard`)

- **Platform Overview (`/admin/dashboard`):** View real-time platform counts (users, pending role verifications, active supplies, active orders, open support tickets) via `/api/admin/overview`.
- **Operations (`/admin/users`, `/admin/listings`, `/admin/orders`, `/admin/impact`):** Review user verification queues, supply listings, platform orders, and marketplace impact metrics.
