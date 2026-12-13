import { apiClient } from "@/lib/api/apiClient";
import { ApiError } from "@/lib/api/apiError";
import type { QuantityUnit } from "@/lib/quantityUnits";

export interface ProfileSectionCompletion {
  sectionKey: "personal" | "contact" | "farms" | "crops" | "documents" | string;
  completedFields: number;
  totalFields: number;
  completionPct: number;
  complete: boolean;
  missingItems: string[];
}

export interface FarmerProfileData {
  farmerId: number;
  roleAccountId: number;
  userId: number;
  fullName: string;
  mobileNumber: string;
  mobileVerified: boolean;
  email: string | null;
  emailVerified: boolean;
  preferredLanguage: string;
  dateOfBirth: string | null;
  gender: string | null;
  hasProfilePhoto: boolean;
  village: string | null;
  taluka: string | null;
  district: string | null;
  state: string | null;
  pinCode: string | null;
  residentialAddress: string | null;
  communicationAddress: string | null;
  contactPreference: string | null;
  farmLocation: string | null;
  farmSize: number | null;
  farmSizeUnit: string | null;
  farmingType: "CONVENTIONAL" | "ORGANIC" | "NATURAL" | "MIXED" | null;
  verificationStatus: "PENDING" | "UNDER_REVIEW" | "VERIFIED" | "REJECTED" | "RESUBMISSION_REQUIRED";
  accountStatus: string;
  roleStatus: string;
  memberSince: string;
  updatedAt: string;
  profileCompleted: boolean;
  profileCompletionPct: number;
  missingProfileFields: string[];
  completionBreakdown: ProfileSectionCompletion[];
}

export interface FarmerProfileUpdatePayload {
  fullName?: string;
  email?: string;
  preferredLanguage?: string;
  dateOfBirth?: string | null;
  gender?: string | null;
  village?: string;
  taluka?: string;
  district?: string;
  state?: string;
  pinCode?: string;
  residentialAddress?: string;
  communicationAddress?: string;
  contactPreference?: string;
  farmLocation?: string;
  farmSize?: number;
  farmSizeUnit?: string;
  farmingType?: "CONVENTIONAL" | "ORGANIC" | "NATURAL" | "MIXED";
}

export interface FarmSummaryMetrics {
  totalFarms: number;
  activeFarms: number;
  totalAreaAcres: number;
  cultivatedAreaAcres: number;
  ownedAreaAcres: number;
  leasedAreaAcres: number;
  sharedAreaAcres: number;
  irrigatedFarmsCount: number;
}

export interface FarmerFarmItem {
  id: number;
  farmName: string;
  farmAddress: string | null;
  village: string | null;
  taluka: string | null;
  district: string | null;
  state: string | null;
  pinCode: string | null;
  totalArea: number;
  cultivatedArea: number | null;
  availableArea: number | null;
  areaUnit: string;
  ownershipType: "OWNED" | "LEASED" | "SHARED_CULTIVATION" | "OTHER";
  surveyNumber: string | null;
  leaseDetails: string | null;
  latitude: number | null;
  longitude: number | null;
  locationAccuracyMeters: number | null;
  locationUpdatedAt: string | null;
  irrigationAvailable: boolean;
  waterSource: string | null;
  irrigationType: string | null;
  storageFacilities: string | null;
  farmEquipment: string | null;
  protectedCultivation: boolean;
  infrastructureNotes: string | null;
  registrationStatus: "ACTIVE" | "INACTIVE";
  linkedCropsCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface FarmListResponse {
  summary: FarmSummaryMetrics;
  farms: FarmerFarmItem[];
}

export interface FarmUpsertPayload {
  farmName: string;
  farmAddress?: string;
  village?: string;
  taluka?: string;
  district?: string;
  state?: string;
  pinCode?: string;
  totalArea: number;
  cultivatedArea?: number | null;
  availableArea?: number | null;
  areaUnit?: string;
  ownershipType: "OWNED" | "LEASED" | "SHARED_CULTIVATION" | "OTHER";
  surveyNumber?: string;
  leaseDetails?: string;
  latitude?: number | null;
  longitude?: number | null;
  locationAccuracyMeters?: number | null;
  irrigationAvailable?: boolean;
  waterSource?: string;
  irrigationType?: string;
  storageFacilities?: string;
  farmEquipment?: string;
  protectedCultivation?: boolean;
  infrastructureNotes?: string;
  registrationStatus?: "ACTIVE" | "INACTIVE";
}

export interface FarmLocationUpdatePayload {
  farmAddress?: string;
  village?: string;
  taluka?: string;
  district?: string;
  state?: string;
  pinCode?: string;
  latitude?: number | null;
  longitude?: number | null;
  locationAccuracyMeters?: number | null;
}

export interface CultivationActivityItem {
  id: number;
  activityDate: string;
  activityType: string;
  growthStage: string | null;
  description: string;
  createdAt: string;
}

export interface FarmerCropItem {
  id: number;
  farmId: number | null;
  farmName: string | null;
  productId: number | null;
  cropName: string;
  cropVariety: string | null;
  plotReference: string | null;
  season: "KHARIF" | "RABI" | "ZAID" | "PERENNIAL" | "ANNUAL";
  cultivatedArea: number | null;
  areaUnit: string | null;
  sowingDate: string | null;
  expectedHarvestDate: string | null;
  actualHarvestDate: string | null;
  growthStage: string;
  cropStatus: "PLANNED" | "ACTIVE" | "HARVESTED" | "COMPLETED" | "FAILED";
  irrigationMethod: string | null;
  harvestedQuantity: number | null;
  harvestQuantityUnit: QuantityUnit | null;
  harvestStatus: "PENDING" | "PARTIAL" | "COMPLETED" | "NOT_HARVESTED";
  fertilizerNotes: string | null;
  pestDiseaseNotes: string | null;
  notes: string | null;
  activities: CultivationActivityItem[];
  createdAt: string;
  updatedAt: string;
}

export interface CropSummaryMetrics {
  totalCrops: number;
  activeCrops: number;
  plannedCrops: number;
  harvestedOrCompletedCrops: number;
  upcomingHarvestsCount: number;
}

export interface ProductCatalogOption {
  id: number;
  name: string;
  category: string | null;
}

export interface FarmerCropListResponse {
  summary: CropSummaryMetrics;
  crops: FarmerCropItem[];
  productOptions: ProductCatalogOption[];
}

export interface CropUpsertPayload {
  farmId?: number | null;
  productId?: number | null;
  cropName: string;
  cropVariety?: string;
  plotReference?: string;
  season: "KHARIF" | "RABI" | "ZAID" | "PERENNIAL" | "ANNUAL";
  cultivatedArea?: number | null;
  areaUnit?: string;
  sowingDate?: string | null;
  expectedHarvestDate?: string | null;
  actualHarvestDate?: string | null;
  growthStage?: string;
  cropStatus?: string;
  irrigationMethod?: string;
  harvestedQuantity?: number | null;
  harvestQuantityUnit?: QuantityUnit | null;
  harvestStatus?: string;
  fertilizerNotes?: string;
  pestDiseaseNotes?: string;
  notes?: string;
}

export interface CultivationActivityPayload {
  activityDate: string;
  activityType: string;
  growthStage?: string;
  description: string;
}

export interface FarmerDocumentItem {
  id: number;
  documentType: string;
  documentCategory: string;
  documentName: string;
  originalFileName: string | null;
  contentType: string | null;
  fileSizeBytes: number | null;
  expiryDate: string | null;
  expired: boolean;
  farmId: number | null;
  farmName: string | null;
  reviewStatus: string;
  effectiveStatus: string;
  rejectionReason: string | null;
  reviewedAt: string | null;
  uploadedAt: string;
  updatedAt: string;
  replacedById: number | null;
  downloadEndpoint: string;
}

export interface DocumentCategoryStatus {
  category: string;
  totalDocuments: number;
  summaryStatus: string;
}

export interface FarmerDocumentListResponse {
  categorySummary: DocumentCategoryStatus[];
  documents: FarmerDocumentItem[];
}

export class Stage4ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function callJson<T>(
  path: string,
  method: "GET" | "POST" | "PUT" | "DELETE" = "GET",
  body?: unknown
): Promise<T> {
  try {
    return await apiClient.request<T>(path, { method, body });
  } catch (error) {
    if (error instanceof ApiError) {
      throw new Stage4ApiError(error.status, error.message);
    }
    throw new Stage4ApiError(0, error instanceof Error ? error.message : "Request failed");
  }
}

export function fetchFarmerProfile(): Promise<FarmerProfileData> {
  return callJson<FarmerProfileData>("/api/farmer/profile");
}

export function updateFarmerProfile(
  payload: FarmerProfileUpdatePayload
): Promise<FarmerProfileData> {
  return callJson<FarmerProfileData>("/api/farmer/profile", "PUT", payload);
}

export function uploadFarmerPhoto(file: File): Promise<FarmerProfileData> {
  const form = new FormData();
  form.append("file", file);
  return callJson<FarmerProfileData>("/api/farmer/profile/photo", "POST", form);
}

export async function fetchFarmerPhotoBlobUrl(): Promise<string> {
  const { blob } = await apiClient.requestBlob("/api/farmer/profile/photo");
  return URL.createObjectURL(blob);
}

export function deleteFarmerPhoto(): Promise<FarmerProfileData> {
  return callJson<FarmerProfileData>("/api/farmer/profile/photo", "DELETE");
}

export function fetchFarmerFarms(): Promise<FarmListResponse> {
  return callJson<FarmListResponse>("/api/farmer/farms");
}

export function createFarmerFarm(payload: FarmUpsertPayload): Promise<FarmerFarmItem> {
  return callJson<FarmerFarmItem>("/api/farmer/farms", "POST", payload);
}

export function updateFarmerFarm(
  farmId: number,
  payload: FarmUpsertPayload
): Promise<FarmerFarmItem> {
  return callJson<FarmerFarmItem>(`/api/farmer/farms/${farmId}`, "PUT", payload);
}

export function updateFarmerFarmLocation(
  farmId: number,
  payload: FarmLocationUpdatePayload
): Promise<FarmerFarmItem> {
  return callJson<FarmerFarmItem>(`/api/farmer/farms/${farmId}/location`, "PUT", payload);
}

export function deleteFarmerFarm(farmId: number): Promise<{ message: string }> {
  return callJson<{ message: string }>(`/api/farmer/farms/${farmId}`, "DELETE");
}

export function fetchFarmerCrops(): Promise<FarmerCropListResponse> {
  return callJson<FarmerCropListResponse>("/api/farmer/crops");
}

export function createFarmerCrop(payload: CropUpsertPayload): Promise<FarmerCropItem> {
  return callJson<FarmerCropItem>("/api/farmer/crops", "POST", payload);
}

export function updateFarmerCrop(
  cropId: number,
  payload: CropUpsertPayload
): Promise<FarmerCropItem> {
  return callJson<FarmerCropItem>(`/api/farmer/crops/${cropId}`, "PUT", payload);
}

export function addCultivationActivity(
  cropId: number,
  payload: CultivationActivityPayload
): Promise<CultivationActivityItem> {
  return callJson<CultivationActivityItem>(`/api/farmer/crops/${cropId}/activities`, "POST", payload);
}

export function deleteFarmerCrop(cropId: number): Promise<{ message: string }> {
  return callJson<{ message: string }>(`/api/farmer/crops/${cropId}`, "DELETE");
}

export function fetchFarmerDocuments(): Promise<FarmerDocumentListResponse> {
  return callJson<FarmerDocumentListResponse>("/api/farmer/documents");
}

export function uploadFarmerDocument(params: {
  documentType: string;
  documentCategory?: string;
  documentName?: string;
  expiryDate?: string;
  farmId?: number | null;
  file: File;
}): Promise<FarmerDocumentItem> {
  const form = new FormData();
  form.append("documentType", params.documentType);
  if (params.documentCategory) form.append("documentCategory", params.documentCategory);
  if (params.documentName) form.append("documentName", params.documentName);
  if (params.expiryDate) form.append("expiryDate", params.expiryDate);
  if (params.farmId) form.append("farmId", String(params.farmId));
  form.append("file", params.file);
  return callJson<FarmerDocumentItem>("/api/farmer/documents", "POST", form);
}

export function replaceFarmerDocument(
  docId: number,
  params: {
    documentName?: string;
    expiryDate?: string;
    file: File;
  }
): Promise<FarmerDocumentItem> {
  const form = new FormData();
  if (params.documentName) form.append("documentName", params.documentName);
  if (params.expiryDate) form.append("expiryDate", params.expiryDate);
  form.append("file", params.file);
  return callJson<FarmerDocumentItem>(`/api/farmer/documents/${docId}/replace`, "POST", form);
}

export async function fetchFarmerDocumentBlob(
  docId: number
): Promise<{ blob: Blob; contentType: string }> {
  return apiClient.requestBlob(`/api/farmer/documents/${docId}/file`);
}

export function deleteFarmerDocument(docId: number): Promise<{ message: string }> {
  return callJson<{ message: string }>(`/api/farmer/documents/${docId}`, "DELETE");
}
