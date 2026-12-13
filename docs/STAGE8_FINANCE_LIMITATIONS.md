# Stage 8 finance integration notes

The buyer and farmer finance views reuse the existing orders, payments, invoices,
refunds, disputes, settlements, and financial transaction records. Buyer
transactions are queried by the authenticated buyer account and use backend
pagination. No new financial tables or duplicate purchase records are introduced.

## Gateway dependency

The repository currently has no provider-specific checkout, webhook verification,
refund, or payout adapter. `APP_PAYMENT_PROVIDER`, API-key, and webhook-secret
values alone are not sufficient to safely process money. Payment initiation and
webhook settlement therefore return service unavailable, refund completion and
payout completion are blocked, and finance views describe this limitation.

Before enabling those operations, implement and review a provider adapter that
creates checkout sessions, validates the provider's exact signed event format,
handles event replay and payment state transitions, and performs/verifies refunds
and payouts. Store provider credentials in the deployment secret manager. Do not
mark any financial record successful based only on browser input or the presence
of credentials.

## Current buyer finance scope

- Payment overview, outstanding recorded order value, gross recorded payments,
  and separately recorded refunds.
- Buyer-owned paginated transaction ledger, order documents, refund requests,
  and payment disputes.
- Monthly order/payment totals from existing dashboard records.
- Order documents are platform records, not tax invoices; no tax treatment,
  delivery due dates, partial-payment policy, or PDF-generation service is
  inferred.
- No payment collection, negotiation, purchase-order, or logistics workflow is
  added here.
