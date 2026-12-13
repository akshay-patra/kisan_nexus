import { apiClient } from "@/lib/api/apiClient";

export interface FpoOrderItemDto {
  id: number;
  productId: number | null;
  productNameSnapshot: string;
  qualityGradeSnapshot: string | null;
  supplyListingId: number | null;
  aggregationId: number | null;
  quantity: number;
  unit: string;
  unitPrice: number;
  lineTotal: number;
}

export interface FpoOrderDto {
  id: number;
  orderNumber: string;
  buyerId: number | null;
  status: string;
  subtotal: number;
  logisticsFee: number | null;
  totalAmount: number;
  currency: string;
  deliveryAddressSnapshot: string | null;
  placedAt: string;
  items: FpoOrderItemDto[];
}

export function getFpoLogisticsOrders(): Promise<FpoOrderDto[]> {
  return apiClient.request<FpoOrderDto[]>("/api/fpo/stage9/logistics/orders");
}
