import test from "node:test";
import assert from "node:assert/strict";
import { BUYER_NAV_GROUPS } from "../src/lib/buyerNavigation";
import { FARMER_NAV_GROUPS } from "../src/lib/farmerNavigation";
import {
  getVisibleAdminNavItems,
  getVisibleBuyerNavGroups,
  getVisibleFarmerNavGroups,
  isAdminRouteVisible,
  isBuyerRouteVisible,
  isFarmerRouteVisible,
} from "../src/lib/mvpVisibility";

test("Farmer demo visibility hides deferred modules while keeping core trading navigation", () => {
  const demoGroups = getVisibleFarmerNavGroups(FARMER_NAV_GROUPS, true);
  const groupIds = demoGroups.map((g) => g.id);
  assert.equal(groupIds.includes("farmIntelligence"), false);
  assert.equal(groupIds.includes("finance"), false);
  assert.equal(groupIds.includes("supplyManagement"), true);
  assert.equal(groupIds.includes("bidsOrders"), true);
  assert.equal(groupIds.includes("logistics"), true);

  const itemIds = new Set(demoGroups.flatMap((g) => g.items.map((i) => i.id)));
  assert.equal(itemIds.has("collectionCentres"), false);
  assert.equal(itemIds.has("earningsOverviewSub"), false);
  assert.equal(itemIds.has("mySupplies"), true);
  assert.equal(itemIds.has("activeOrders"), true);

  assert.equal(isFarmerRouteVisible("/farmer/intelligence/supply", true), false);
  assert.equal(isFarmerRouteVisible("/farmer/earnings", true), false);
  assert.equal(isFarmerRouteVisible("/farmer/logistics/centres", true), false);
  assert.equal(isFarmerRouteVisible("/farmer/supply/add", true), true);
  assert.equal(isFarmerRouteVisible("/farmer/orders/12", true), true);

  // Full platform mode restores every group and route
  assert.equal(getVisibleFarmerNavGroups(FARMER_NAV_GROUPS, false).length, FARMER_NAV_GROUPS.length);
  assert.equal(isFarmerRouteVisible("/farmer/intelligence/supply", false), true);
});

test("Buyer demo visibility removes disabled items and non-MVP groups while preserving restoration", () => {
  const demoGroups = getVisibleBuyerNavGroups(BUYER_NAV_GROUPS, true);
  const groupIds = demoGroups.map((g) => g.id);
  assert.equal(groupIds.includes("paymentsFinance"), false);
  assert.equal(groupIds.includes("reportsAnalytics"), false);
  assert.equal(groupIds.includes("supplierNetwork"), false);
  assert.equal(groupIds.includes("communication"), false);
  assert.equal(groupIds.includes("productDiscovery"), true);
  assert.equal(groupIds.includes("ordersFulfilment"), true);

  for (const g of demoGroups) {
    for (const item of g.items) {
      assert.equal(item.implemented, true, `${item.id} in demo nav must be implemented`);
    }
  }

  assert.equal(isBuyerRouteVisible("/buyer/finance", true), false);
  assert.equal(isBuyerRouteVisible("/buyer/support", true), false);
  assert.equal(isBuyerRouteVisible("/buyer/marketplace/5", true), true);
  assert.equal(isBuyerRouteVisible("/buyer/orders/8", true), true);

  assert.equal(getVisibleBuyerNavGroups(BUYER_NAV_GROUPS, false).length, BUYER_NAV_GROUPS.length);
  assert.equal(isBuyerRouteVisible("/buyer/finance", false), true);
});

test("Admin demo visibility limits sidebar and routes to Dashboard and Supply Verification", () => {
  const demoItems = getVisibleAdminNavItems(true).map((i) => i.id);
  assert.deepEqual(demoItems, ["dashboard", "listings"]);
  assert.equal(isAdminRouteVisible("/admin/listings", true), true);
  assert.equal(isAdminRouteVisible("/admin/users", true), false);
  assert.equal(isAdminRouteVisible("/admin/orders", true), false);
  assert.equal(isAdminRouteVisible("/admin/users", false), true);
});
