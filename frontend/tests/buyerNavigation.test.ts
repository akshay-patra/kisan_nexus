import test from "node:test";
import assert from "node:assert/strict";
import { existsSync, readFileSync } from "node:fs";
import path from "node:path";
import {
  BUYER_NAV_GROUPS,
  isBuyerNavItemActive,
  resolveActiveBuyerNavMatch,
} from "../src/lib/buyerNavigation";

function findItem(id: string) {
  return BUYER_NAV_GROUPS.flatMap((group) => group.items).find((item) => item.id === id);
}

test("Stage 3 and Stage 5 buyer navigation points to implemented experiences", () => {
  for (const id of [
    "marketIntelligence",
    "activityOverview",
    "recommendedSupplies",
    "supplierComparison",
  ]) {
    const item = findItem(id);
    assert.ok(item?.implemented, `${id} should be enabled`);
    assert.ok(item.href, `${id} should have a destination`);
  }

  assert.equal(findItem("procurementIntelligence")?.implemented, false);
});

test("Stage 6 buyer requirements, responses, and performance navigate to live sections", () => {
  for (const id of [
    "myRequirements",
    "createRequirement",
    "requirementResponses",
    "requirementPerformance",
  ]) {
    const item = findItem(id);
    assert.ok(item?.implemented, `${id} should be enabled`);
    assert.ok(item.href, `${id} should have a destination`);
  }

  assert.equal(findItem("myRequirements")?.href, "/buyer/requirements#all");
  assert.equal(findItem("requirementResponses")?.href, "/buyer/requirements#responses");
  assert.equal(findItem("requirementPerformance")?.href, "/buyer/requirements#performance");
  assert.equal(findItem("supplierApplications")?.implemented, false);
  assert.ok(findItem("supplierApplications")?.disabledReasonKey);

  const match = resolveActiveBuyerNavMatch("/buyer/requirements", "#responses");
  assert.equal(match.item?.id, "requirementResponses");
});

test("dashboard fragment navigation highlights only its matching sidebar item", () => {
  const hash = "#activity-overview";

  assert.equal(
    isBuyerNavItemActive("/buyer/dashboard", "/buyer/dashboard#activity-overview", hash),
    true
  );
  assert.equal(
    isBuyerNavItemActive("/buyer/dashboard", "/buyer/dashboard#market-intelligence", hash),
    false
  );
  assert.equal(
    isBuyerNavItemActive("/buyer/dashboard", "/buyer/dashboard", hash),
    false
  );

  const match = resolveActiveBuyerNavMatch("/buyer/dashboard", hash);
  assert.equal(match.item?.id, "activityOverview");
});

test("comparison, Stage 7 offers and orders navigation target implemented pages", () => {
  const comparison = findItem("supplierComparison");
  assert.equal(comparison?.href, "/buyer/marketplace#marketplace-results");
  assert.equal(
    isBuyerNavItemActive(
      "/buyer/marketplace",
      comparison?.href,
      "#marketplace-results"
    ),
    true
  );

  for (const id of ["nearbySuppliers", "supplierApplications"]) {
    const item = findItem(id);
    assert.equal(item?.implemented, false, `${id} should remain disabled`);
  }

  assert.equal(findItem("receivedOffers")?.href, "/buyer/offers");
  assert.equal(findItem("receivedOffers")?.implemented, true);
  assert.equal(findItem("activeOrders")?.href, "/buyer/orders");
  assert.equal(findItem("activeOrders")?.implemented, true);
  assert.ok(findItem("nearbySuppliers")?.disabledReasonKey);
  assert.ok(findItem("supplierApplications")?.disabledReasonKey);
});

test("Stage 8 buyer finance navigation targets live finance sections", () => {
  const financeSections = {
    paymentOverview: "payment-overview",
    pendingPayments: "pending-payments",
    transactions: "transactions",
    invoicesReceipts: "invoices-receipts",
    refundsDisputes: "refunds-disputes",
  };

  for (const [id, anchor] of Object.entries(financeSections)) {
    const item = findItem(id);
    assert.equal(item?.implemented, true, `${id} should be enabled`);
    assert.equal(item?.href, `/buyer/finance#${anchor}`);
  }
});

test("Stage 9 buyer logistics, supplier network, and communication routes are enabled", () => {
  for (const id of [
    "pickupScheduling",
    "deliveryTracking",
    "qualityInspection",
    "quantityVerification",
    "deliveryIssues",
    "mySuppliers",
    "preferredSuppliers",
    "supplierPerformance",
    "messages",
    "supportComplaints",
  ]) {
    const item = findItem(id);
    assert.equal(item?.implemented, true, `${id} should be enabled`);
    assert.ok(item?.href, `${id} should have a destination`);
  }

  assert.equal(findItem("nearbySuppliers")?.implemented, false);
});

test("every enabled buyer destination resolves to a page or a real section anchor", () => {
  const frontendRoot = process.cwd();
  const anchorSources: Record<string, string> = {
    "/buyer/dashboard": path.join(
      frontendRoot,
      "src",
      "app",
      "buyer",
      "dashboard",
      "BuyerDashboard.tsx"
    ),
    "/buyer/marketplace": path.join(
      frontendRoot,
      "src",
      "app",
      "buyer",
      "marketplace",
      "BuyerMarketplace.tsx"
    ),
    "/buyer/requirements": path.join(
      frontendRoot,
      "src",
      "app",
      "buyer",
      "requirements",
      "BuyerRequirements.tsx"
    ),
    "/buyer/finance": path.join(
      frontendRoot,
      "src",
      "app",
      "buyer",
      "finance",
      "BuyerFinance.tsx"
    ),
  };

  for (const item of BUYER_NAV_GROUPS.flatMap((group) => group.items)) {
    if (!item.implemented || !item.href) continue;

    const [route, anchor] = item.href.split("#", 2);
    const pagePath = path.join(
      frontendRoot,
      "src",
      "app",
      ...route.split("/").filter(Boolean),
      "page.tsx"
    );
    assert.ok(existsSync(pagePath), `${item.id} page should exist at ${route}`);

    if (anchor) {
      const sourcePath = anchorSources[route];
      assert.ok(sourcePath, `${item.id} anchor should have a source file`);
      assert.ok(
        readFileSync(sourcePath, "utf8").includes(`id="${anchor}"`),
        `${item.id} target #${anchor} should exist`
      );
    }
  }
});
