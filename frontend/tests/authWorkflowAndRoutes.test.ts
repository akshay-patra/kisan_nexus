import test from "node:test";
import assert from "node:assert/strict";
import { ApiClient } from "../src/lib/api/apiClient";
import { createAuthApi } from "../src/lib/auth/authApi";
import {
  getDashboardRouteForRole,
  maskEmail,
  validatePasswordPolicyClient,
} from "../src/lib/auth/authRoutes";
import { createInMemoryTokenStore } from "../src/lib/auth/tokenStore";

test("role dashboard mapping, email masking, and 12-72 byte password policy", () => {
  assert.equal(getDashboardRouteForRole("FARMER"), "/farmer/dashboard");
  assert.equal(getDashboardRouteForRole("BUYER"), "/buyer/dashboard");
  assert.equal(getDashboardRouteForRole("FPO"), "/fpo/dashboard");
  assert.equal(getDashboardRouteForRole("ADMIN"), "/admin/dashboard");
  assert.equal(getDashboardRouteForRole(null), "/login");

  assert.equal(maskEmail("kartik@example.com"), "ka***@example.com");

  assert.equal(validatePasswordPolicyClient("Short11Char") !== null, true);
  assert.equal(validatePasswordPolicyClient("a".repeat(73)) !== null, true);
  assert.equal(validatePasswordPolicyClient("password1234") !== null, true);
  assert.equal(validatePasswordPolicyClient("correct horse battery staple"), null);
});

test("authApi wires registration, OTP, email/mobile login, role selection, recovery, and logout contracts", async () => {
  const store = createInMemoryTokenStore();
  const requests: Array<{ url: string; method: string; auth: string | null; body: unknown }> = [];

  const client = new ApiClient({
    baseUrl: "",
    tokenStore: store,
    fetchImpl: async (input, init) => {
      const url = String(input);
      const method = init?.method ?? "GET";
      const headers = new Headers(init?.headers);
      const body = init?.body ? JSON.parse(String(init.body)) : null;
      requests.push({ url, method, auth: headers.get("authorization"), body });

      if (url === "/api/auth/otp/send" || url === "/api/auth/otp/verify") {
        return new Response(JSON.stringify({ success: true, message: "OK" }), { status: 200 });
      }
      if (url === "/api/auth/register") {
        return new Response(
          JSON.stringify({
            id: 1,
            roleAccountId: 10,
            profileId: 20,
            fullName: body.fullName,
            mobileNumber: "+919876543210",
            email: body.email,
            role: body.role,
            message: "Registration successful",
          }),
          { status: 201 }
        );
      }
      if (url === "/api/auth/login") {
        return new Response(
          JSON.stringify({
            userId: 1,
            fullName: "Multi User",
            mobileNumber: "+919876543210",
            email: "multi@example.com",
            accessToken: null,
            preAuthToken: "preauth.jwt.token",
            tokenType: "Bearer",
            expiresIn: 300,
            requiresRoleSelection: true,
            requiresRoleCreation: false,
            selectedRole: null,
            availableRoles: [
              { roleAccountId: 10, role: "FARMER", email: "multi@example.com", emailVerified: true, profileCompleted: true },
              { roleAccountId: 11, role: "BUYER", email: "multi@example.com", emailVerified: true, profileCompleted: true },
            ],
            message: "Select an active role to continue",
          }),
          { status: 200 }
        );
      }
      if (url === "/api/auth/role/select") {
        return new Response(
          JSON.stringify({
            userId: 1,
            fullName: "Multi User",
            mobileNumber: "+919876543210",
            email: "multi@example.com",
            accessToken: "buyer.access.jwt",
            preAuthToken: null,
            tokenType: "Bearer",
            expiresIn: 900,
            requiresRoleSelection: false,
            requiresRoleCreation: false,
            selectedRole: {
              roleAccountId: 11,
              role: "BUYER",
              email: "multi@example.com",
              emailVerified: true,
              profileCompleted: true,
            },
            availableRoles: [],
            message: "Role selected successfully",
          }),
          { status: 200 }
        );
      }
      if (url === "/api/auth/forgot-password") {
        return new Response(
          JSON.stringify({ success: true, message: "Generic recovery message" }),
          { status: 200 }
        );
      }
      if (url === "/api/auth/forgot-password/verify-otp") {
        return new Response(
          JSON.stringify({ verified: true, resetToken: "opaque_reset_tok", expiresIn: 600, message: "Verified" }),
          { status: 200 }
        );
      }
      if (url === "/api/auth/reset-password") {
        return new Response(JSON.stringify({ success: true, message: "Password updated" }), { status: 200 });
      }
      if (url === "/api/auth/logout") {
        return new Response(JSON.stringify({ message: "Logged out successfully" }), { status: 200 });
      }
      throw new Error(`Unexpected endpoint: ${url}`);
    },
  });

  const api = createAuthApi(client);

  await api.sendOtp({ destination: "fpo@example.com", purpose: "EMAIL_VERIFICATION" });
  await api.verifyOtp({ destination: "fpo@example.com", otp: "123456", purpose: "EMAIL_VERIFICATION" });
  const reg = await api.register({
    fullName: "Fpo Lead",
    mobileNumber: "9876543210",
    email: "fpo@example.com",
    password: "StrongPassword123",
    role: "FPO",
    fpoName: "Sahyadri FPO",
  });
  assert.equal(reg.role, "FPO");

  const loginResp = await api.login({ identifier: "multi@example.com", password: "StrongPassword123" });
  assert.equal(loginResp.requiresRoleSelection, true);
  assert.equal(loginResp.preAuthToken, "preauth.jwt.token");

  const roleResp = await api.selectRole(loginResp.preAuthToken!, { roleAccountId: 11 });
  assert.equal(roleResp.selectedRole?.role, "BUYER");
  assert.equal(requests.find((r) => r.url === "/api/auth/role/select")?.auth, "Bearer preauth.jwt.token");

  await api.forgotPassword({ email: "multi@example.com" });
  const fpVerify = await api.verifyForgotPasswordOtp({ email: "multi@example.com", otp: "123456" });
  assert.equal(fpVerify.resetToken, "opaque_reset_tok");

  const resetRes = await api.resetPassword({
    resetToken: fpVerify.resetToken!,
    newPassword: "NewStrongPassword123",
    confirmPassword: "NewStrongPassword123",
  });
  assert.equal(resetRes.success, true);

  const logoutRes = await api.logout();
  assert.equal(logoutRes.message, "Logged out successfully");
});
