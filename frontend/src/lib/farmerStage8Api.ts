import { apiClient, createIdempotencyKey } from "@/lib/api/apiClient";

export type PaymentStatus =
  | "CREATED"
  | "INITIATED"
  | "PROCESSING"
  | "SUCCESSFUL"
  | "FAILED"
  | "CANCELLED"
  | "REFUND_PENDING"
  | "PARTIALLY_REFUNDED"
  | "REFUNDED";

export type SettlementStatus =
  | "NOT_ELIGIBLE"
  | "ELIGIBLE"
  | "PENDING"
  | "PROCESSING"
  | "COMPLETED"
  | "FAILED"
  | "ON_HOLD"
  | "REVERSED";

export type FinancialTransactionCategory =
  | "BUYER_PAYMENT"
  | "FARMER_EARNING"
  | "PLATFORM_FEE"
  | "AUTHORIZED_DEDUCTION"
  | "SETTLEMENT"
  | "REFUND"
  | "ADJUSTMENT"
  | "REVERSAL";

export type EntryDirection = "CREDIT" | "DEBIT";

export type RefundStatus =
  | "REQUESTED"
  | "UNDER_REVIEW"
  | "APPROVED"
  | "REJECTED"
  | "PROCESSING"
  | "COMPLETED"
  | "FAILED";

export type FinancialDisputeStatus =
  | "OPEN"
  | "UNDER_REVIEW"
  | "AWAITING_INFO"
  | "RESOLVED"
  | "REJECTED"
  | "CLOSED";

export type PayoutVerificationStatus = "PENDING" | "VERIFIED" | "REJECTED";

export interface GatewayStatusDto {
  configured: boolean;
  provider: string;
  message: string;
}

export interface EarningsBreakdownPoint {
  label: string;
  amount: number;
  count: number;
}

export interface FinancialActivityItemDto {
  id: number;
  transactionReference: string;
  orderId: number | null;
  orderNumber: string | null;
  counterpartyName: string;
  category: FinancialTransactionCategory;
  direction: EntryDirection;
  amount: number;
  currency: string;
  description: string;
  status: string;
  createdAt: string;
}

export interface EarningsOverviewDto {
  gatewayStatus: GatewayStatusDto;
  totalOrderValue: number;
  grossFarmerEarnings: number;
  paymentsReceived: number;
  pendingPayments: number;
  availableForSettlement: number;
  settlementInProgress: number;
  successfullySettled: number;
  refundsAndDeductions: number;
  platformFeePercent: number;
  taxPercent: number;
  currency: string;
  monthlyTrend: EarningsBreakdownPoint[];
  cropBreakdown: EarningsBreakdownPoint[];
  paymentStatusDistribution: Record<string, number>;
  recentActivity: FinancialActivityItemDto[];
}

export interface PaymentDto {
  id: number;
  paymentReference: string;
  orderId: number;
  orderNumber: string;
  buyerId: number;
  buyerName: string;
  farmerId: number;
  farmerName: string;
  grossOrderAmount: number;
  paymentAmount: number;
  refundedAmount: number;
  currency: string;
  paymentMethod: string | null;
  gatewayProvider: string;
  gatewayOrderRef: string | null;
  gatewayPaymentRef: string | null;
  status: PaymentStatus;
  failureReason: string | null;
  initiatedAt: string | null;
  verifiedAt: string | null;
  createdAt: string;
}

export interface SettlementItemDto {
  id: number;
  orderId: number;
  orderNumber: string;
  paymentId: number | null;
  grossAmount: number;
  feeAmount: number;
  deductionAmount: number;
  netAmount: number;
}

export interface SettlementDto {
  id: number;
  settlementReference: string;
  farmerId: number;
  periodLabel: string | null;
  grossAmount: number;
  platformFeeAmount: number;
  deductionAmount: number;
  adjustmentAmount: number;
  netPayableAmount: number;
  currency: string;
  payoutProvider: string;
  payoutReference: string | null;
  status: SettlementStatus;
  failureReason: string | null;
  initiatedAt: string | null;
  completedAt: string | null;
  createdAt: string;
  items: SettlementItemDto[];
}

export interface SettlementSummaryDto {
  payoutGatewayStatus: GatewayStatusDto;
  totalEligibleAmount: number;
  awaitingSettlement: number;
  processingAmount: number;
  completedAmount: number;
  failedAmount: number;
  settlements: SettlementDto[];
}

export interface TransactionPageDto {
  items: FinancialActivityItemDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface InvoiceDto {
  id: number;
  invoiceNumber: string;
  orderId: number;
  orderNumber: string;
  paymentId: number | null;
  documentType: string;
  sellerName: string;
  buyerName: string;
  grossAmount: number;
  feeAmount: number;
  taxAmount: number;
  totalAmount: number;
  currency: string;
  paymentStatus: string;
  issuedAt: string;
}

export interface RefundDto {
  id: number;
  refundReference: string;
  paymentId: number;
  paymentReference: string;
  orderId: number;
  orderNumber: string;
  refundAmount: number;
  currency: string;
  reason: string;
  status: RefundStatus;
  providerRefundRef: string | null;
  resolutionNote: string | null;
  resolvedAt: string | null;
  createdAt: string;
}

export interface FinancialDisputeDto {
  id: number;
  disputeReference: string;
  orderId: number;
  orderNumber: string;
  paymentId: number | null;
  raisedByRole: string;
  raisedByName: string;
  subject: string;
  description: string;
  disputedAmount: number | null;
  status: FinancialDisputeStatus;
  resolutionNote: string | null;
  resolvedAt: string | null;
  createdAt: string;
}

export interface PayoutAccountDto {
  id: number;
  accountHolderName: string;
  bankName: string;
  ifscCode: string;
  accountNumberMasked: string;
  accountNumberLast4: string;
  upiIdMasked: string | null;
  verificationStatus: PayoutVerificationStatus;
  verificationNote: string | null;
  primary: boolean;
  verifiedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export function getFarmerEarningsOverview(): Promise<EarningsOverviewDto> {
  return apiClient.request<EarningsOverviewDto>("/api/farmer/finance/earnings");
}

export function listFarmerPayments(): Promise<PaymentDto[]> {
  return apiClient.request<PaymentDto[]>("/api/farmer/finance/payments");
}

export function getFarmerSettlements(): Promise<SettlementSummaryDto> {
  return apiClient.request<SettlementSummaryDto>("/api/farmer/finance/settlements");
}

export function requestFarmerSettlement(payload: {
  orderId: number;
  periodLabel?: string;
  idempotencyKey?: string;
}): Promise<SettlementDto> {
  return apiClient.request<SettlementDto>("/api/farmer/finance/settlements", {
    method: "POST",
    body: {
      ...payload,
      idempotencyKey: payload.idempotencyKey?.trim() || createIdempotencyKey("stl"),
    },
  });
}

export function listFarmerTransactions(page = 0, size = 20): Promise<TransactionPageDto> {
  return apiClient.request<TransactionPageDto>(
    `/api/farmer/finance/transactions?page=${page}&size=${size}`
  );
}

export function exportFarmerTransactionsCsv(): Promise<{
  blob: Blob;
  contentType: string;
}> {
  return apiClient.requestBlob("/api/farmer/finance/transactions/export");
}

export function listFarmerInvoices(): Promise<InvoiceDto[]> {
  return apiClient.request<InvoiceDto[]>("/api/farmer/finance/invoices");
}

export function generateFarmerOrderInvoice(orderId: number): Promise<InvoiceDto> {
  return apiClient.request<InvoiceDto>(`/api/farmer/finance/invoices/order/${orderId}`, {
    method: "POST",
  });
}

export function listFarmerRefunds(): Promise<RefundDto[]> {
  return apiClient.request<RefundDto[]>("/api/farmer/finance/refunds");
}

export function requestFarmerRefund(payload: {
  paymentId: number;
  refundAmount: number;
  reason: string;
  idempotencyKey?: string;
}): Promise<RefundDto> {
  return apiClient.request<RefundDto>("/api/farmer/finance/refunds", {
    method: "POST",
    body: {
      ...payload,
      idempotencyKey: payload.idempotencyKey?.trim() || createIdempotencyKey("ref"),
    },
  });
}

export function listFarmerDisputes(): Promise<FinancialDisputeDto[]> {
  return apiClient.request<FinancialDisputeDto[]>("/api/farmer/finance/disputes");
}

export function createFarmerDispute(payload: {
  orderId: number;
  paymentId?: number;
  subject: string;
  description: string;
  disputedAmount?: number;
}): Promise<FinancialDisputeDto> {
  return apiClient.request<FinancialDisputeDto>("/api/farmer/finance/disputes", {
    method: "POST",
    body: payload,
  });
}

export function listFarmerPayoutAccounts(): Promise<PayoutAccountDto[]> {
  return apiClient.request<PayoutAccountDto[]>("/api/farmer/finance/payout-accounts");
}

export function saveFarmerPayoutAccount(payload: {
  accountHolderName: string;
  bankName: string;
  ifscCode: string;
  accountNumber: string;
  upiId?: string;
}): Promise<PayoutAccountDto> {
  return apiClient.request<PayoutAccountDto>("/api/farmer/finance/payout-accounts", {
    method: "POST",
    body: payload,
  });
}
