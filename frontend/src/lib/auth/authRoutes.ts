import type { UserRole } from "@/types/auth";

export const ROLE_DASHBOARD_ROUTES: Record<UserRole, string> = {
  FARMER: "/farmer/dashboard",
  FPO: "/fpo/dashboard",
  BUYER: "/buyer/dashboard",
  ADMIN: "/admin/dashboard",
};

export function getDashboardRouteForRole(role: UserRole | null | undefined): string {
  if (!role) {
    return "/login";
  }
  return ROLE_DASHBOARD_ROUTES[role] ?? "/login";
}

export function getPortalPrefixForRole(role: UserRole): string {
  switch (role) {
    case "FARMER":
      return "/farmer";
    case "FPO":
      return "/fpo";
    case "BUYER":
      return "/buyer";
    case "ADMIN":
      return "/admin";
  }
}

export function maskEmail(email: string): string {
  const trimmed = email.trim();
  const atIndex = trimmed.indexOf("@");
  if (atIndex <= 1) {
    return trimmed;
  }
  const local = trimmed.slice(0, atIndex);
  const domain = trimmed.slice(atIndex + 1);
  const visiblePrefix = local.slice(0, Math.min(2, local.length));
  return `${visiblePrefix}***@${domain}`;
}

export function validatePasswordPolicyClient(password: string): string | null {
  if (!password || !password.trim()) {
    return "Password is required.";
  }
  if (password.length < 12) {
    return "Password must be at least 12 characters long.";
  }
  const utf8Bytes = new TextEncoder().encode(password).length;
  if (utf8Bytes > 72) {
    return "Password must not exceed 72 UTF-8 bytes.";
  }
  if (/^(.)\1+$/.test(password)) {
    return "Password cannot consist of the same character repeated.";
  }
  const commonWeak = new Set([
    "password1234",
    "password12345",
    "password@123",
    "123456789012",
    "1234567890123",
    "qwertyuiop12",
    "letmein12345",
    "admin1234567",
    "kisannexus12",
    "kisannexus123",
    "welcome12345",
  ]);
  if (commonWeak.has(password.trim().toLowerCase())) {
    return "This password is too common. Please choose a stronger passphrase.";
  }
  return null;
}
