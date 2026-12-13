import { apiClient } from "@/lib/api/apiClient";
import type {
  FinancialDisputeDto,
  InvoiceDto,
  PaymentDto,
  RefundDto,
  TransactionPageDto,
} from "@/lib/farmerStage8Api";

export function listBuyerPayments(): Promise<PaymentDto[]> {
  return apiClient.request<PaymentDto[]>("/api/buyer/finance/payments");
}

export function listBuyerTransactions(page = 0, size = 20): Promise<TransactionPageDto> {
  return apiClient.request<TransactionPageDto>(
    `/api/buyer/finance/transactions?page=${page}&size=${size}`
  );
}

export function listBuyerInvoices(): Promise<InvoiceDto[]> {
  return apiClient.request<InvoiceDto[]>("/api/buyer/finance/invoices");
}

export function generateBuyerOrderInvoice(orderId: number): Promise<InvoiceDto> {
  return apiClient.request<InvoiceDto>(`/api/buyer/finance/invoices/order/${orderId}`, {
    method: "POST",
  });
}

export function listBuyerRefunds(): Promise<RefundDto[]> {
  return apiClient.request<RefundDto[]>("/api/buyer/finance/refunds");
}

export function requestBuyerRefund(payload: {
  paymentId: number;
  refundAmount: number;
  reason: string;
  idempotencyKey: string;
}): Promise<RefundDto> {
  return apiClient.request<RefundDto>("/api/buyer/finance/refunds", {
    method: "POST",
    body: payload,
  });
}

export function listBuyerDisputes(): Promise<FinancialDisputeDto[]> {
  return apiClient.request<FinancialDisputeDto[]>("/api/buyer/finance/disputes");
}

export function createBuyerDispute(payload: {
  orderId: number;
  paymentId: number;
  subject: string;
  description: string;
  disputedAmount?: number;
}): Promise<FinancialDisputeDto> {
  return apiClient.request<FinancialDisputeDto>("/api/buyer/finance/disputes", {
    method: "POST",
    body: payload,
  });
}

