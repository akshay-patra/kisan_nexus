import { apiClient } from "@/lib/api/apiClient";
import { tokenStore } from "@/lib/auth/tokenStore";
import type {
  ActiveSessionDto,
  DeactivationRequestDto,
  NotificationPreferenceDto,
  UserPreferenceDto,
} from "@/lib/farmerStage9Api";

export type {
  ActiveSessionDto,
  DeactivationRequestDto,
  NotificationPreferenceDto,
  UserPreferenceDto,
};

export interface ProfileSectionCompletion {
  sectionKey: string;
  label: string;
  earnedPoints: number;
  maxPoints: number;
  completed: boolean;
}

export interface BuyerFullProfileDto {
  buyerId: number;
  roleAccountId: number;
  userId: number;
  accountHolderName: string;
  organizationName: string | null;
  tradeName: string | null;
  buyerType: string | null;
  businessCategory: string | null;
  businessDescription: string | null;
  yearEstablished: number | null;
  websiteUrl: string | null;
  registrationNumber: string | null;
  taxId: string | null;
  primaryContactName: string | null;
  contactDesignation: string | null;
  email: string | null;
  emailVerified: boolean;
  mobileNumber: string | null;
  mobileVerified: boolean;
  businessPhone: string | null;
  alternateContact: string | null;
  communicationPreference: string | null;
  preferredLanguage: string;
  registeredLocation: string | null;
  operationalLocation: string | null;
  deliveryLocation: string | null;
  billingAddress: string | null;
  preferredVarieties: string | null;
  minOrderQuantity: number | null;
  maxOrderQuantity: number | null;
  quantityUnit: string | null;
  expectedQuality: string | null;
  purchasingFrequency: string | null;
  deliveryPreference: string | null;
  profilePublic: boolean;
  hasLogo: boolean;
  verificationStatus: "PENDING" | "UNDER_REVIEW" | "VERIFIED" | "REJECTED" | "RESUBMISSION_REQUIRED";
  accountStatus: string;
  roleStatus: string;
  memberSince: string;
  updatedAt: string;
  profileCompleted: boolean;
  profileCompletionPct: number;
  missingProfileFields: string[];
  completionBreakdown: ProfileSectionCompletion[];
  multiUserStaffSupported: boolean;
  multiUserStaffNote: string;
}

export interface BuyerDocumentDto {
  id: number;
  documentType: string;
  documentCategory: string | null;
  documentName: string;
  originalFileName: string | null;
  contentType: string | null;
  fileSizeBytes: number | null;
  reviewStatus: "PENDING" | "UNDER_REVIEW" | "VERIFIED" | "REJECTED" | "RESUBMISSION_REQUIRED";
  rejectionReason: string | null;
  expiryDate: string | null;
  expired: boolean;
  replacedById: number | null;
  uploadedAt: string;
  updatedAt: string;
}

export interface VerificationChecklistItemDto {
  documentType: string;
  label: string;
  recommended: boolean;
  uploaded: boolean;
  uiStatus: string;
  latestDocumentId: number | null;
  rejectionReason: string | null;
}

export interface VerificationHistoryEventDto {
  auditId: number;
  action: string;
  actorName: string;
  metadataJson: string | null;
  occurredAt: string;
}

export interface BuyerVerificationOverviewDto {
  overallVerificationStatus: string;
  buyerType: string | null;
  overallUiStatus: string;
  uploadedDocumentsCount: number;
  verifiedDocumentsCount: number;
  rejectedOrResubmitCount: number;
  checklist: VerificationChecklistItemDto[];
  documents: BuyerDocumentDto[];
  history: VerificationHistoryEventDto[];
}

export interface BuyerDeliveryAddressDto {
  id: number;
  label: string;
  contactPerson: string;
  phoneNumber: string;
  buildingPremises: string | null;
  streetLocality: string | null;
  cityTownVillage: string;
  district: string | null;
  state: string;
  pinCode: string;
  country: string;
  deliveryInstructions: string | null;
  isDefault: boolean;
  referencedByOrders: boolean;
  createdAt: string;
  updatedAt: string;
}

export function fetchBuyerFullProfile(): Promise<BuyerFullProfileDto> {
  return apiClient.request<BuyerFullProfileDto>("/api/buyer/stage4/profile");
}

export function updateBuyerBusinessInfo(payload: {
  organizationName: string;
  tradeName?: string | null;
  buyerType: string;
  businessCategory?: string | null;
  businessDescription?: string | null;
  yearEstablished?: number | null;
  websiteUrl?: string | null;
  registrationNumber?: string | null;
  taxId?: string | null;
  preferredVarieties?: string | null;
  minOrderQuantity?: number | null;
  maxOrderQuantity?: number | null;
  quantityUnit?: string | null;
  expectedQuality?: string | null;
  purchasingFrequency?: string | null;
  deliveryPreference?: string | null;
  profilePublic?: boolean;
}): Promise<BuyerFullProfileDto> {
  return apiClient.request<BuyerFullProfileDto>("/api/buyer/stage4/profile/business", {
    method: "PUT",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function updateBuyerContactInfo(payload: {
  primaryContactName: string;
  contactDesignation?: string | null;
  email?: string | null;
  businessPhone?: string | null;
  alternateContact?: string | null;
  communicationPreference?: string | null;
  preferredLanguage?: string | null;
}): Promise<BuyerFullProfileDto> {
  return apiClient.request<BuyerFullProfileDto>("/api/buyer/stage4/profile/contact", {
    method: "PUT",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function updateBuyerLocationInfo(payload: {
  registeredLocation?: string | null;
  operationalLocation?: string | null;
  deliveryLocation?: string | null;
  billingAddress?: string | null;
}): Promise<BuyerFullProfileDto> {
  return apiClient.request<BuyerFullProfileDto>("/api/buyer/stage4/profile/location", {
    method: "PUT",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function uploadBuyerLogo(file: File): Promise<BuyerFullProfileDto> {
  const form = new FormData();
  form.append("file", file);
  return apiClient.request<BuyerFullProfileDto>("/api/buyer/stage4/profile/logo", {
    method: "POST",
    body: form,
    retryAfterRefresh: true,
  });
}

export function deleteBuyerLogo(): Promise<BuyerFullProfileDto> {
  return apiClient.request<BuyerFullProfileDto>("/api/buyer/stage4/profile/logo", {
    method: "DELETE",
    retryAfterRefresh: true,
  });
}

export function fetchBuyerVerification(): Promise<BuyerVerificationOverviewDto> {
  return apiClient.request<BuyerVerificationOverviewDto>("/api/buyer/stage4/verification");
}

export function uploadBuyerDocument(payload: {
  documentType: string;
  documentName?: string;
  expiryDate?: string;
  file: File;
}): Promise<BuyerDocumentDto> {
  const form = new FormData();
  form.append("documentType", payload.documentType);
  if (payload.documentName) form.append("documentName", payload.documentName);
  if (payload.expiryDate) form.append("expiryDate", payload.expiryDate);
  form.append("file", payload.file);
  return apiClient.request<BuyerDocumentDto>("/api/buyer/stage4/documents", {
    method: "POST",
    body: form,
    retryAfterRefresh: true,
  });
}

export function replaceBuyerDocument(
  docId: number,
  payload: { documentName?: string; expiryDate?: string; file: File }
): Promise<BuyerDocumentDto> {
  const form = new FormData();
  if (payload.documentName) form.append("documentName", payload.documentName);
  if (payload.expiryDate) form.append("expiryDate", payload.expiryDate);
  form.append("file", payload.file);
  return apiClient.request<BuyerDocumentDto>(
    `/api/buyer/stage4/documents/${docId}/replace`,
    {
      method: "POST",
      body: form,
      retryAfterRefresh: true,
    }
  );
}

export function deleteBuyerDocument(docId: number): Promise<{ message: string }> {
  return apiClient.request<{ message: string }>(`/api/buyer/stage4/documents/${docId}`, {
    method: "DELETE",
    retryAfterRefresh: true,
  });
}

export async function downloadBuyerProtectedFile(url: string, fallbackName: string): Promise<void> {
  const token = tokenStore.getAccessToken();
  const res = await fetch(url, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  if (!res.ok) {
    throw new Error("Unable to download protected file");
  }
  const blob = await res.blob();
  const objUrl = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = objUrl;
  a.download = fallbackName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(objUrl), 1500);
}

export function fetchBuyerAddresses(): Promise<BuyerDeliveryAddressDto[]> {
  return apiClient.request<BuyerDeliveryAddressDto[]>("/api/buyer/stage4/addresses");
}

export function createBuyerAddress(payload: {
  label: string;
  contactPerson: string;
  phoneNumber: string;
  buildingPremises?: string;
  streetLocality?: string;
  cityTownVillage: string;
  district?: string;
  state: string;
  pinCode: string;
  country?: string;
  deliveryInstructions?: string;
  isDefault: boolean;
}): Promise<BuyerDeliveryAddressDto> {
  return apiClient.request<BuyerDeliveryAddressDto>("/api/buyer/stage4/addresses", {
    method: "POST",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function updateBuyerAddress(
  addressId: number,
  payload: {
    label: string;
    contactPerson: string;
    phoneNumber: string;
    buildingPremises?: string;
    streetLocality?: string;
    cityTownVillage: string;
    district?: string;
    state: string;
    pinCode: string;
    country?: string;
    deliveryInstructions?: string;
    isDefault: boolean;
  }
): Promise<BuyerDeliveryAddressDto> {
  return apiClient.request<BuyerDeliveryAddressDto>(
    `/api/buyer/stage4/addresses/${addressId}`,
    {
      method: "PUT",
      body: payload,
      retryAfterRefresh: true,
    }
  );
}

export function setDefaultBuyerAddress(addressId: number): Promise<BuyerDeliveryAddressDto> {
  return apiClient.request<BuyerDeliveryAddressDto>(
    `/api/buyer/stage4/addresses/${addressId}/default`,
    {
      method: "PATCH",
      retryAfterRefresh: true,
    }
  );
}

export function deleteBuyerAddress(addressId: number): Promise<{ message: string }> {
  return apiClient.request<{ message: string }>(`/api/buyer/stage4/addresses/${addressId}`, {
    method: "DELETE",
    retryAfterRefresh: true,
  });
}

// Account Settings & Security (Stage 9 parity)
export function fetchBuyerPreferences(): Promise<UserPreferenceDto> {
  return apiClient.request<UserPreferenceDto>("/api/buyer/stage9/preferences");
}

export function updateBuyerPreferences(
  payload: Partial<UserPreferenceDto>
): Promise<UserPreferenceDto> {
  return apiClient.request<UserPreferenceDto>("/api/buyer/stage9/preferences", {
    method: "PUT",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function fetchBuyerNotificationPrefs(): Promise<NotificationPreferenceDto> {
  return apiClient.request<NotificationPreferenceDto>(
    "/api/buyer/stage9/notification-preferences"
  );
}

export function updateBuyerNotificationPrefs(
  payload: Partial<NotificationPreferenceDto>
): Promise<NotificationPreferenceDto> {
  return apiClient.request<NotificationPreferenceDto>(
    "/api/buyer/stage9/notification-preferences",
    {
      method: "PUT",
      body: payload,
      retryAfterRefresh: true,
    }
  );
}

export function fetchBuyerSessions(): Promise<ActiveSessionDto[]> {
  return apiClient.request<ActiveSessionDto[]>("/api/buyer/stage9/security/sessions");
}

export function revokeBuyerSession(sessionId: number): Promise<{ revoked: boolean }> {
  return apiClient.request<{ revoked: boolean }>(
    `/api/buyer/stage9/security/sessions/${sessionId}`,
    { method: "DELETE", retryAfterRefresh: true }
  );
}

export function revokeAllBuyerSessions(): Promise<{ revokedAll: boolean }> {
  return apiClient.request<{ revokedAll: boolean }>(
    "/api/buyer/stage9/security/sessions/revoke-all",
    { method: "POST", retryAfterRefresh: true }
  );
}

export function changeBuyerPassword(payload: {
  currentPassword: string;
  newPassword: string;
}): Promise<{ changed: boolean }> {
  return apiClient.request<{ changed: boolean }>(
    "/api/buyer/stage9/security/change-password",
    {
      method: "POST",
      body: payload,
      retryAfterRefresh: true,
    }
  );
}

export function fetchBuyerDeactivations(): Promise<DeactivationRequestDto[]> {
  return apiClient.request<DeactivationRequestDto[]>(
    "/api/buyer/stage9/security/deactivation-requests"
  );
}

export function requestBuyerDeactivation(reason: string): Promise<DeactivationRequestDto> {
  return apiClient.request<DeactivationRequestDto>(
    "/api/buyer/stage9/security/deactivation-requests",
    {
      method: "POST",
      body: { reason },
      retryAfterRefresh: true,
    }
  );
}
