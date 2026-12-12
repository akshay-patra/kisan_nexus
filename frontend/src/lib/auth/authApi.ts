import { apiClient, ApiClient } from "../api/apiClient";
import type {
  AuthMeResponse,
  ForgotPasswordRequestPayload,
  ForgotPasswordResponse,
  ForgotPasswordVerifyOtpRequestPayload,
  ForgotPasswordVerifyOtpResponse,
  LoginRequestPayload,
  LoginResponse,
  LogoutResponse,
  OtpResponse,
  OtpSendRequest,
  OtpVerifyRequest,
  RegisterRequestPayload,
  RegistrationResponse,
  ResetPasswordRequestPayload,
  ResetPasswordResponse,
  SelectRoleRequestPayload,
} from "@/types/auth";

export function createAuthApi(client: ApiClient = apiClient) {
  return {
    sendOtp(payload: OtpSendRequest): Promise<OtpResponse> {
      return client.request<OtpResponse>("/api/auth/otp/send", {
        method: "POST",
        body: payload,
        requiresAuth: false,
      });
    },

    resendOtp(payload: OtpSendRequest): Promise<OtpResponse> {
      return client.request<OtpResponse>("/api/auth/otp/resend", {
        method: "POST",
        body: payload,
        requiresAuth: false,
      });
    },

    verifyOtp(payload: OtpVerifyRequest): Promise<OtpResponse> {
      return client.request<OtpResponse>("/api/auth/otp/verify", {
        method: "POST",
        body: payload,
        requiresAuth: false,
      });
    },

    register(payload: RegisterRequestPayload): Promise<RegistrationResponse> {
      return client.request<RegistrationResponse>("/api/auth/register", {
        method: "POST",
        body: payload,
        requiresAuth: false,
      });
    },

    login(payload: LoginRequestPayload): Promise<LoginResponse> {
      return client.request<LoginResponse>("/api/auth/login", {
        method: "POST",
        body: payload,
        requiresAuth: false,
      });
    },

    selectRole(
      preAuthToken: string,
      payload: SelectRoleRequestPayload
    ): Promise<LoginResponse> {
      return client.request<LoginResponse>("/api/auth/role/select", {
        method: "POST",
        body: payload,
        bearerToken: preAuthToken,
        skipAuthRefresh: true,
      });
    },

    getMe(): Promise<AuthMeResponse> {
      return client.request<AuthMeResponse>("/api/auth/me", {
        method: "GET",
      });
    },

    logout(): Promise<LogoutResponse> {
      return client.request<LogoutResponse>("/api/auth/logout", {
        method: "POST",
        skipAuthRefresh: true,
      });
    },

    forgotPassword(
      payload: ForgotPasswordRequestPayload
    ): Promise<ForgotPasswordResponse> {
      return client.request<ForgotPasswordResponse>("/api/auth/forgot-password", {
        method: "POST",
        body: payload,
        requiresAuth: false,
      });
    },

    verifyForgotPasswordOtp(
      payload: ForgotPasswordVerifyOtpRequestPayload
    ): Promise<ForgotPasswordVerifyOtpResponse> {
      return client.request<ForgotPasswordVerifyOtpResponse>(
        "/api/auth/forgot-password/verify-otp",
        {
          method: "POST",
          body: payload,
          requiresAuth: false,
        }
      );
    },

    resetPassword(
      payload: ResetPasswordRequestPayload
    ): Promise<ResetPasswordResponse> {
      return client.request<ResetPasswordResponse>("/api/auth/reset-password", {
        method: "POST",
        body: payload,
        requiresAuth: false,
      });
    },
  };
}

export const authApi = createAuthApi();
