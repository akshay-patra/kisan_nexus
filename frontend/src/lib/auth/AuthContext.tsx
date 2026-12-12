"use client";

import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";
import { apiClient } from "@/lib/api/apiClient";
import { ApiError } from "@/lib/api/apiError";
import { authApi } from "./authApi";
import { tokenStore } from "./tokenStore";
import type {
  AuthenticatedUser,
  AuthMeResponse,
  LoginResponse,
  PendingRoleSelectionState,
  RoleAccountSummary,
  UserRole,
} from "@/types/auth";

export type AuthStatus = "loading" | "authenticated" | "unauthenticated";

export interface AuthContextValue {
  status: AuthStatus;
  isAuthenticated: boolean;
  isLoading: boolean;
  user: AuthenticatedUser | null;
  activeRoleAccount: RoleAccountSummary | null;
  activeRole: UserRole | null;
  availableRoles: RoleAccountSummary[];
  authorities: string[];
  pendingRoleSelection: PendingRoleSelectionState | null;
  login: (identifier: string, password: string) => Promise<LoginResponse>;
  selectRole: (roleAccountId: number) => Promise<LoginResponse>;
  cancelRoleSelection: () => void;
  restoreSession: () => Promise<boolean>;
  logout: () => Promise<void>;
  clearAuthState: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>("loading");
  const [user, setUser] = useState<AuthenticatedUser | null>(null);
  const [activeRoleAccount, setActiveRoleAccount] =
    useState<RoleAccountSummary | null>(null);
  const [availableRoles, setAvailableRoles] = useState<RoleAccountSummary[]>([]);
  const [authorities, setAuthorities] = useState<string[]>([]);
  const [pendingRoleSelection, setPendingRoleSelection] =
    useState<PendingRoleSelectionState | null>(null);

  const clearAuthState = useCallback(() => {
    tokenStore.clear();
    setUser(null);
    setActiveRoleAccount(null);
    setAvailableRoles([]);
    setAuthorities([]);
    setPendingRoleSelection(null);
    setStatus("unauthenticated");
  }, []);

  const applyMeResponse = useCallback((me: AuthMeResponse) => {
    setUser({
      userId: me.userId,
      fullName: me.fullName,
      mobileNumber: me.mobileNumber,
      email: me.email,
      emailVerified: me.emailVerified,
      mobileVerified: me.mobileVerified,
      identityStatus: me.identityStatus,
    });
    setActiveRoleAccount(me.selectedRole);
    setAvailableRoles(me.availableRoles ?? []);
    setAuthorities(me.authorities ?? []);
    setPendingRoleSelection(null);
    setStatus("authenticated");
  }, []);

  const hydrateCurrentUser = useCallback(async (): Promise<boolean> => {
    const me = await authApi.getMe();
    applyMeResponse(me);
    return true;
  }, [applyMeResponse]);

  const restoreSession = useCallback(async (): Promise<boolean> => {
    setStatus("loading");
    try {
      // Preserve single-flight access token across React 19 StrictMode remounts.
      const existingToken = tokenStore.getAccessToken();
      const token = existingToken ?? (await apiClient.refreshAccessToken());
      if (!token) {
        clearAuthState();
        return false;
      }
      await hydrateCurrentUser();
      return true;
    } catch {
      clearAuthState();
      return false;
    }
  }, [clearAuthState, hydrateCurrentUser]);

  useEffect(() => {
    apiClient.setLifecycleHandlers({
      onRefreshed: (refreshResp) => {
        if (refreshResp.selectedRole) {
          setActiveRoleAccount(refreshResp.selectedRole);
        }
      },
      onSessionExpired: () => {
        clearAuthState();
      },
    });
  }, [clearAuthState]);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const existingToken = tokenStore.getAccessToken();
        const token = existingToken ?? (await apiClient.refreshAccessToken());
        if (!active) return;
        if (!token) {
          clearAuthState();
          return;
        }
        const me = await authApi.getMe();
        if (!active) return;
        applyMeResponse(me);
      } catch {
        if (active) {
          clearAuthState();
        }
      }
    })();

    return () => {
      active = false;
    };
  }, [applyMeResponse, clearAuthState]);

  const login = useCallback(
    async (identifier: string, password: string): Promise<LoginResponse> => {
      const response = await authApi.login({ identifier, password });

      if (response.requiresRoleCreation) {
        clearAuthState();
        throw new ApiError({
          status: 403,
          code: "FORBIDDEN",
          message:
            response.message ||
            "No active role accounts found for this identity.",
        });
      }

      if (response.requiresRoleSelection && response.preAuthToken) {
        tokenStore.clear();
        setUser(null);
        setActiveRoleAccount(null);
        setAvailableRoles(response.availableRoles ?? []);
        setAuthorities(["PRE_AUTH"]);
        setPendingRoleSelection({
          preAuthToken: response.preAuthToken,
          userId: response.userId,
          fullName: response.fullName,
          mobileNumber: response.mobileNumber,
          email: response.email,
          availableRoles: response.availableRoles ?? [],
        });
        setStatus("unauthenticated");
        return response;
      }

      if (!response.accessToken) {
        clearAuthState();
        throw new ApiError({
          status: 401,
          code: "UNAUTHORIZED",
          message: response.message || "Authentication failed.",
        });
      }

      tokenStore.setAccessToken(response.accessToken);
      try {
        await hydrateCurrentUser();
      } catch (err) {
        clearAuthState();
        throw err;
      }
      return response;
    },
    [clearAuthState, hydrateCurrentUser]
  );

  const selectRole = useCallback(
    async (roleAccountId: number): Promise<LoginResponse> => {
      const preAuthToken = pendingRoleSelection?.preAuthToken;
      if (!preAuthToken) {
        throw new ApiError({
          status: 401,
          code: "UNAUTHORIZED",
          message:
            "Role selection session has expired. Please sign in again.",
        });
      }

      const response = await authApi.selectRole(preAuthToken, {
        roleAccountId,
      });
      if (!response.accessToken) {
        clearAuthState();
        throw new ApiError({
          status: 401,
          code: "UNAUTHORIZED",
          message: "Unable to establish role session. Please sign in again.",
        });
      }

      tokenStore.setAccessToken(response.accessToken);
      try {
        await hydrateCurrentUser();
      } catch (err) {
        clearAuthState();
        throw err;
      }
      return response;
    },
    [clearAuthState, hydrateCurrentUser, pendingRoleSelection]
  );

  const cancelRoleSelection = useCallback(() => {
    setPendingRoleSelection(null);
    setAvailableRoles([]);
    setAuthorities([]);
  }, []);

  const logout = useCallback(async (): Promise<void> => {
    try {
      await authApi.logout();
    } catch {
      // Clear client state even if session is already expired or server unreachable.
    } finally {
      clearAuthState();
    }
  }, [clearAuthState]);

  const value = useMemo<AuthContextValue>(
    () => ({
      status,
      isAuthenticated: status === "authenticated",
      isLoading: status === "loading",
      user,
      activeRoleAccount,
      activeRole: activeRoleAccount?.role ?? null,
      availableRoles,
      authorities,
      pendingRoleSelection,
      login,
      selectRole,
      cancelRoleSelection,
      restoreSession,
      logout,
      clearAuthState,
    }),
    [
      status,
      user,
      activeRoleAccount,
      availableRoles,
      authorities,
      pendingRoleSelection,
      login,
      selectRole,
      cancelRoleSelection,
      restoreSession,
      logout,
      clearAuthState,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used within an AuthProvider");
  }
  return ctx;
}
