import { apiClient } from "@/lib/api/apiClient";
import { ApiError } from "@/lib/api/apiError";
import type { QuantityUnit } from "@/lib/quantityUnits";

export interface SupplyOverviewSummary {
  totalSupplies: number;
  activeSupplies: number;
  draftSupplies: number;
  pendingVerificationSupplies: number;
  pausedSupplies: number;
  partiallySoldSupplies: number;
  soldOutSupplies: number;
  rejectedSupplies: number;
  expiredSupplies: number;
}

export interface TrustSignalsDto {
  farmerAccountVerified: boolean;
  cameraCaptureEvidenceRecorded: boolean;
  locationEvidenceRecorded: boolean;
  qualityPhysicallyInspected: boolean;
}

export interface SupplyImageDto {
  id: number;
  evidenceSource: "CAMERA_CAPTURE" | "FILE_UPLOAD" | string;
  originalFileName: string | null;
  contentType: string | null;
  fileSizeBytes: number | null;
  sha256Hash: string | null;
  captureSessionToken: string | null;
  capturedAt: string | null;
  createdAt: string;
  fileEndpoint: string;
}

export interface LocationEvidenceDto {
  id: number;
  evidenceSource: "BROWSER_GPS" | "MANUAL_FALLBACK" | string;
  latitude: number | null;
  longitude: number | null;
  accuracyMeters: number | null;
  plotReference: string | null;
  deviceCapturedAt: string | null;
  serverReceivedAt: string;
}

export interface StatusHistoryDto {
  id: number;
  fromStatus: string | null;
  toStatus: string;
  reason: string | null;
  changedAt: string;
}

export interface QualityInspectionDto {
  id: number;
  inspectionStatus: string;
  gradeObserved: string | null;
  notes: string | null;
  inspectedAt: string | null;
  createdAt: string;
}

export interface AuditEventDto {
  id: number;
  action: string;
  metadataJson: string | null;
  occurredAt: string;
}

export type SupplyListingStatus =
  | "DRAFT"
  | "PENDING_VERIFICATION"
  | "AVAILABLE"
  | "PAUSED"
  | "RESERVED"
  | "PARTIALLY_ALLOCATED"
  | "SOLD"
  | "REJECTED"
  | "EXPIRED"
  | "CANCELLED";

export type SupplyEvidenceStatus =
  | "NOT_SUBMITTED"
  | "CAPTURE_IN_PROGRESS"
  | "EVIDENCE_SUBMITTED"
  | "UNDER_REVIEW"
  | "EVIDENCE_ACCEPTED"
  | "EVIDENCE_FLAGGED"
  | "EVIDENCE_REJECTED";

export interface SupplyDetailDto {
  id: number;
  farmerId: number;
  farmId: number | null;
  farmName: string | null;
  cropId: number | null;
  cropName: string | null;
  cropVariety: string | null;
  plotReference: string | null;
  productId: number;
  productName: string;
  productCategory: string | null;
  quantityAvailable: number;
  quantityReserved: number;
  remainingQuantity: number;
  unit: QuantityUnit;
  expectedPricePerUnit: number;
  currency: string;
  quality: "A" | "B" | "C";
  location: string | null;
  packagingDetails: string | null;
  description: string | null;
  harvestDate: string | null;
  availableFrom: string;
  availableUntil: string | null;
  status: SupplyListingStatus;
  effectiveStatus: string;
  verificationStatus: SupplyEvidenceStatus;
  inspectionStatus: string;
  evidenceRemarks: string | null;
  verifiedAt: string | null;
  expired: boolean;
  trustSignals: TrustSignalsDto;
  images: SupplyImageDto[];
  locationEvidence: LocationEvidenceDto[];
  statusHistory: StatusHistoryDto[];
  inspections: QualityInspectionDto[];
  auditHistory: AuditEventDto[];
  createdAt: string;
  updatedAt: string;
}

export interface FarmerSupplyPortalListResponse {
  summary: SupplyOverviewSummary;
  supplies: SupplyDetailDto[];
  recentActivity: StatusHistoryDto[];
}

export interface SupplyCreateStage5Payload {
  cropId?: number | null;
  farmId?: number | null;
  productId?: number | null;
  productName?: string;
  cropVariety?: string;
  plotReference?: string;
  quantityAvailable: number;
  unit: QuantityUnit;
  expectedPricePerUnit: number;
  currency?: string;
  quality: "A" | "B" | "C";
  location?: string;
  packagingDetails?: string;
  description?: string;
  harvestDate?: string | null;
  availableFrom?: string | null;
  availableUntil?: string | null;
  saveAsDraft?: boolean;
}

export interface SupplyUpdateStage5Payload {
  cropId?: number | null;
  farmId?: number | null;
  cropVariety?: string;
  plotReference?: string;
  quantityAvailable?: number;
  unit?: QuantityUnit;
  expectedPricePerUnit?: number;
  quality?: "A" | "B" | "C";
  location?: string;
  packagingDetails?: string;
  description?: string;
  harvestDate?: string | null;
  availableFrom?: string | null;
  availableUntil?: string | null;
}

export interface CaptureSessionDto {
  id: number;
  sessionToken: string;
  challengeNonce: string;
  supplyListingId: number | null;
  farmId: number | null;
  cropId: number | null;
  status: string;
  expiresAt: string;
  submittedAt: string | null;
  createdAt: string;
}

export interface SubmitEvidenceResponse {
  supply: SupplyDetailDto;
  session: CaptureSessionDto;
  validationWarnings: string[];
}

export class Stage5ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function callJson<T>(
  path: string,
  method: "GET" | "POST" | "PUT" | "PATCH" | "DELETE" = "GET",
  body?: unknown
): Promise<T> {
  try {
    return await apiClient.request<T>(path, { method, body });
  } catch (error) {
    if (error instanceof ApiError) {
      throw new Stage5ApiError(error.status, error.message);
    }
    throw new Stage5ApiError(0, error instanceof Error ? error.message : "Request failed");
  }
}

export function fetchSupplyPortalOverview(): Promise<FarmerSupplyPortalListResponse> {
  return callJson<FarmerSupplyPortalListResponse>("/api/farmer/supply-portal");
}

export function fetchSupplyDetail(listingId: number): Promise<SupplyDetailDto> {
  return callJson<SupplyDetailDto>(`/api/farmer/supply-portal/${listingId}`);
}

export function createSupplyStage5(
  payload: SupplyCreateStage5Payload
): Promise<SupplyDetailDto> {
  return callJson<SupplyDetailDto>("/api/farmer/supply-portal", "POST", payload);
}

export function updateSupplyStage5(
  listingId: number,
  payload: SupplyUpdateStage5Payload
): Promise<SupplyDetailDto> {
  return callJson<SupplyDetailDto>(
    `/api/farmer/supply-portal/${listingId}`,
    "PUT",
    payload
  );
}

export function transitionSupplyStatus(
  listingId: number,
  targetStatus: SupplyListingStatus,
  reason?: string
): Promise<SupplyDetailDto> {
  return callJson<SupplyDetailDto>(
    `/api/farmer/supply-portal/${listingId}/status`,
    "PATCH",
    { targetStatus, reason }
  );
}

export function deleteSupplyStage5(listingId: number): Promise<{ message: string }> {
  return callJson<{ message: string }>(
    `/api/farmer/supply-portal/${listingId}`,
    "DELETE"
  );
}

export function createCaptureSession(params: {
  supplyListingId?: number | null;
  farmId?: number | null;
  cropId?: number | null;
}): Promise<CaptureSessionDto> {
  return callJson<CaptureSessionDto>(
    "/api/farmer/supply-portal/capture-sessions",
    "POST",
    params
  );
}

export function submitCaptureEvidence(
  listingId: number,
  params: {
    sessionToken: string;
    challengeNonce: string;
    evidenceSource: "CAMERA_CAPTURE" | "FILE_UPLOAD";
    latitude?: number | null;
    longitude?: number | null;
    accuracyMeters?: number | null;
    locationSource?: "BROWSER_GPS" | "MANUAL_FALLBACK" | null;
    deviceCapturedAt?: string | null;
    files: File[];
    fileSources?: Array<"CAMERA_CAPTURE" | "FILE_UPLOAD">;
    fileCapturedAts?: string[];
  }
): Promise<SubmitEvidenceResponse> {
  const form = new FormData();
  form.append("sessionToken", params.sessionToken);
  form.append("challengeNonce", params.challengeNonce);
  form.append("evidenceSource", params.evidenceSource);
  if (params.latitude !== null && params.latitude !== undefined) {
    form.append("latitude", String(params.latitude));
  }
  if (params.longitude !== null && params.longitude !== undefined) {
    form.append("longitude", String(params.longitude));
  }
  if (params.accuracyMeters !== null && params.accuracyMeters !== undefined) {
    form.append("accuracyMeters", String(params.accuracyMeters));
  }
  if (params.locationSource) {
    form.append("locationSource", params.locationSource);
  }
  if (params.deviceCapturedAt) {
    form.append("deviceCapturedAt", params.deviceCapturedAt);
  }
  for (const src of params.fileSources ?? []) {
    form.append("fileSources", src);
  }
  for (const ts of params.fileCapturedAts ?? []) {
    form.append("fileCapturedAts", ts);
  }
  for (const file of params.files) {
    form.append("files", file);
  }
  return callJson<SubmitEvidenceResponse>(
    `/api/farmer/supply-portal/${listingId}/evidence`,
    "POST",
    form
  );
}

export async function fetchSupplyImageBlobUrl(
  listingId: number,
  imageId: number
): Promise<string> {
  const { blob } = await apiClient.requestBlob(
    `/api/farmer/supply-portal/${listingId}/images/${imageId}`
  );
  return URL.createObjectURL(blob);
}

export function deleteSupplyImage(
  listingId: number,
  imageId: number
): Promise<{ message: string }> {
  return callJson<{ message: string }>(
    `/api/farmer/supply-portal/${listingId}/images/${imageId}`,
    "DELETE"
  );
}
