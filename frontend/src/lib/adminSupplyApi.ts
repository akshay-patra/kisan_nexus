import { apiClient } from "@/lib/api/apiClient";
import type { SupplyDetailDto, SupplyEvidenceStatus, SupplyListingStatus } from "@/lib/farmerStage5Api";

export interface AdminVerifySupplyPayload {
  verificationStatus: SupplyEvidenceStatus;
  inspectionStatus?: "NOT_INSPECTED" | "PENDING_INSPECTION" | "PASSED" | "FAILED";
  gradeObserved?: "A" | "B" | "C";
  remarks?: string;
}

export function listAdminSupplies(params?: {
  status?: SupplyListingStatus;
  verificationStatus?: SupplyEvidenceStatus;
}): Promise<SupplyDetailDto[]> {
  const query = new URLSearchParams();
  if (params?.status) query.set("status", params.status);
  if (params?.verificationStatus) query.set("verificationStatus", params.verificationStatus);
  const qs = query.toString();
  return apiClient.request<SupplyDetailDto[]>(`/api/admin/supply${qs ? `?${qs}` : ""}`);
}

export function getAdminSupplyDetail(listingId: number): Promise<SupplyDetailDto> {
  return apiClient.request<SupplyDetailDto>(`/api/admin/supply/${listingId}`);
}

export function verifyAdminSupply(
  listingId: number,
  payload: AdminVerifySupplyPayload
): Promise<SupplyDetailDto> {
  return apiClient.request<SupplyDetailDto>(`/api/admin/supply/${listingId}/verify`, {
    method: "PATCH",
    body: payload,
    retryAfterRefresh: true,
  });
}

export async function fetchAdminSupplyImageObjectUrl(
  listingId: number,
  imageId: number
): Promise<string> {
  const { blob } = await apiClient.requestBlob(`/api/admin/supply/${listingId}/images/${imageId}`);
  return URL.createObjectURL(blob);
}
