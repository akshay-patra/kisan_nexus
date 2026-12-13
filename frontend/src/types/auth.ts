export type UserRole = "FARMER" | "BUYER" | "FPO" | "ADMIN";

export type RegistrationRole = Exclude<UserRole, "ADMIN">;

export type IdentityStatus = "ACTIVE" | "SUSPENDED" | "DEACTIVATED";

export type OtpPurpose =
  | "EMAIL_VERIFICATION"
  | "FORGOT_PASSWORD"
  | "ADD_ROLE";

export interface RoleAccountSummary {
  roleAccountId: number;
  role: UserRole;
  email: string | null;
  emailVerified: boolean;
  profileCompleted: boolean;
}

export interface ApiErrorResponsePayload {
  status?: number;
  message?: string;
  code?: string;
  timestamp?: string;
  error?: string;
  path?: string;
  fieldErrors?: Record<string, string>;
  errors?: Array<{
    field?: string;
    defaultMessage?: string;
  }>;
}

export interface OtpSendRequest {
  destination: string;
  purpose: OtpPurpose;
}

export interface OtpVerifyRequest {
  destination: string;
  otp: string;
  purpose: OtpPurpose;
}

export interface OtpResponse {
  success: boolean;
  message: string;
}

export interface RegisterRequestPayload {
  fullName: string;
  mobileNumber: string;
  email: string;
  password: string;
  role: RegistrationRole;
  preferredLanguage?: string;
  location?: string;
  organizationName?: string;
  fpoName?: string;
  fpoRegistrationNumber?: string;
  operatingArea?: string;
}

export interface RegistrationResponse {
  id: number;
  roleAccountId: number;
  profileId: number;
  fullName: string;
  mobileNumber: string;
  email: string;
  role: UserRole;
  message: string;
}

export interface LoginRequestPayload {
  identifier: string;
  password: string;
}

export interface LoginResponse {
  userId: number;
  fullName: string;
  mobileNumber: string;
  email: string | null;
  accessToken: string | null;
  preAuthToken: string | null;
  tokenType: string | null;
  expiresIn: number | null;
  requiresRoleSelection: boolean;
  requiresRoleCreation: boolean;
  selectedRole: RoleAccountSummary | null;
  availableRoles: RoleAccountSummary[];
  message: string;
}

export interface SelectRoleRequestPayload {
  roleAccountId: number;
}

export interface RefreshResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  selectedRole: RoleAccountSummary;
  message: string;
}

export interface LogoutResponse {
  message: string;
}

export interface AuthMeResponse {
  userId: number;
  fullName: string;
  mobileNumber: string;
  email: string | null;
  emailVerified: boolean;
  mobileVerified: boolean;
  identityStatus: IdentityStatus;
  selectedRole: RoleAccountSummary;
  availableRoles: RoleAccountSummary[];
  authorities: string[];
}

export interface ForgotPasswordRequestPayload {
  email: string;
}

export interface ForgotPasswordResponse {
  success: boolean;
  message: string;
}

export interface ForgotPasswordVerifyOtpRequestPayload {
  email: string;
  otp: string;
}

export interface ForgotPasswordVerifyOtpResponse {
  verified: boolean;
  resetToken: string | null;
  expiresIn: number;
  message: string;
}

export interface ResetPasswordRequestPayload {
  resetToken: string;
  newPassword: string;
  confirmPassword: string;
}

export interface ResetPasswordResponse {
  success: boolean;
  message: string;
}

export interface AuthenticatedUser {
  userId: number;
  fullName: string;
  mobileNumber: string;
  email: string | null;
  emailVerified: boolean;
  mobileVerified: boolean;
  identityStatus: IdentityStatus;
}

export interface PendingRoleSelectionState {
  preAuthToken: string;
  userId: number;
  fullName: string;
  mobileNumber: string;
  email: string | null;
  availableRoles: RoleAccountSummary[];
}
