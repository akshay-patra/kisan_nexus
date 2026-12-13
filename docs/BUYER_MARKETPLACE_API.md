# Buyer Marketplace API

The buyer marketplace reuses `supply_listings` and does not create a second product or supply catalog.

## Endpoints

- `GET /api/buyer/marketplace/categories` returns categories represented by currently available listings.
- `GET /api/buyer/marketplace/supplies` returns a page (`page`, `size`, `totalElements`, `totalPages`, `last`) of active listings.
- `GET /api/buyer/marketplace/supplies/{listingId}` returns one currently available listing.
- `GET /api/buyer/marketplace/suppliers` returns suppliers with currently available listings.
- `GET /api/buyer/marketplace/saved` lists the authenticated buyer's saved listings.
- `POST /api/buyer/marketplace/saved/{listingId}` saves an active listing for the authenticated buyer.
- `DELETE /api/buyer/marketplace/saved/{listingId}` removes that buyer's saved listing.

Supply search accepts `q`, `category`, `variety`, `minPrice`, `maxPrice`, `minQuantity`, `maxQuantity`, `district`, `state`, `harvestFrom`, `harvestTo`, `availableFrom`, `availableTo`, `cameraEvidence`, `locationEvidence`, `physicallyInspected`, `farmerVerified`, `evidenceAccepted`, `supplierId`, `page`, `size`, and `sort`. Page size is limited to 50. Supported sorts are `priceAsc`, `priceDesc`, `recent`, `quantityDesc`, and `harvestAsc`.

Only active, in-date listings with positive unreserved quantity, active products, and active supplier accounts are discoverable. Public location is limited to district/state; exact farm coordinates are not returned. Evidence indicators reflect separate records: farmer account verification, camera capture, location evidence, accepted listing evidence, and a passed quality inspection. Evidence alone is not represented as proof of authenticity.

Saved-product persistence is introduced by migration `018_buyer_saved_supply_listings.sql`. Apply the migration before using the saved-product endpoints.

## Current data-model limitations

Supply listings reference farmers only; there is no FPO-owned listing relationship to search. The model also has no buyer-location workflow or route-distance service, so nearby-distance, logistics-feasibility, and map-based discovery are not offered. Keep Nearby Suppliers disabled until those dependencies exist.

Supplier Comparison is a frontend comparison of up to three currently loaded listings for the same product; it does not need or call a separate comparison endpoint. Recommended Supplies are sourced from active listings and prioritized by accepted listing evidence, then recency. This is a transparent platform rule, not buyer-personalized matching.

The Stage 3 dashboard can show live requirement and order summaries, but the full buyer requirement workflow (Stage 6) and order workspace (Stage 7) are not enabled in the current portal. Their routes must not display fixture data or simulate successful writes.
