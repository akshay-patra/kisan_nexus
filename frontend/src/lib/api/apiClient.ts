import { ApiError, normalizeHttpApiError, normalizeNetworkError } from "./apiError";
import { tokenStore } from "../auth/tokenStore";
import type { RefreshResponse } from "@/types/auth";

export interface TokenStoreLike {
  getAccessToken(): string | null;
  setAccessToken(token: string | null): void;
  clear(): void;
}

export interface ApiRequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE" | "OPTIONS" | "HEAD";
  body?: unknown;
  headers?: Record<string, string>;
  requiresAuth?: boolean;
  /** Explicit Bearer token (used for PRE_AUTH on /api/auth/role/select). */
  bearerToken?: string;
  /** Override auto-refresh retry behavior after a 401. Defaults to true only for idempotent HTTP methods. */
  retryAfterRefresh?: boolean;
  skipAuthRefresh?: boolean;
  signal?: AbortSignal;
}

export interface ApiClientConfig {
  baseUrl?: string;
  fetchImpl?: typeof fetch;
  tokenStore?: TokenStoreLike;
  onRefreshed?: (response: RefreshResponse) => void;
  onSessionExpired?: () => void;
}

const IDEMPOTENT_METHODS = new Set(["GET", "HEAD", "OPTIONS", "PUT", "DELETE"]);

export function createIdempotencyKey(prefix = "kn"): string {
  if (typeof globalThis.crypto !== "undefined" && typeof globalThis.crypto.randomUUID === "function") {
    return `${prefix}-${globalThis.crypto.randomUUID()}`;
  }
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

const NO_REFRESH_PATHS = [
  "/api/auth/login",
  "/api/auth/register",
  "/api/auth/refresh",
  "/api/auth/logout",
  "/api/auth/role/select",
  "/api/auth/otp/",
  "/api/auth/forgot-password",
  "/api/auth/reset-password",
];

function shouldSkipRefreshForPath(path: string): boolean {
  const cleanPath = path.split("?")[0];
  return NO_REFRESH_PATHS.some((prefix) =>
    prefix.endsWith("/") ? cleanPath.startsWith(prefix) : cleanPath === prefix
  );
}

function normalizeBaseUrl(raw?: string): string {
  if (!raw) return "";
  return raw.trim().replace(/\/+$/, "");
}

export class ApiClient {
  private readonly baseUrl: string;
  private readonly fetchImpl: typeof fetch;
  private readonly store: TokenStoreLike;
  private onRefreshedCallback?: (response: RefreshResponse) => void;
  private onSessionExpiredCallback?: () => void;
  private inFlightRefresh: Promise<string | null> | null = null;

  constructor(config: ApiClientConfig = {}) {
    this.baseUrl = normalizeBaseUrl(
      config.baseUrl ?? process.env.NEXT_PUBLIC_API_BASE_URL
    );
    this.fetchImpl = config.fetchImpl ?? ((...args) => fetch(...args));
    this.store = config.tokenStore ?? tokenStore;
    this.onRefreshedCallback = config.onRefreshed;
    this.onSessionExpiredCallback = config.onSessionExpired;
  }

  setLifecycleHandlers(handlers: {
    onRefreshed?: (response: RefreshResponse) => void;
    onSessionExpired?: () => void;
  }): void {
    this.onRefreshedCallback = handlers.onRefreshed;
    this.onSessionExpiredCallback = handlers.onSessionExpired;
  }

  async refreshAccessToken(): Promise<string | null> {
    if (this.inFlightRefresh) {
      return this.inFlightRefresh;
    }

    this.inFlightRefresh = (async () => {
      try {
        const res = await this.executeFetch("/api/auth/refresh", {
          method: "POST",
          headers: {
            "X-Requested-With": "XMLHttpRequest",
          },
          requiresAuth: false,
          skipAuthRefresh: true,
        });

        const payload = await this.parseJsonSafely(res);
        if (!res.ok) {
          this.store.clear();
          this.onSessionExpiredCallback?.();
          return null;
        }

        const refreshData = payload as RefreshResponse | null;
        if (!refreshData?.accessToken) {
          this.store.clear();
          this.onSessionExpiredCallback?.();
          return null;
        }

        this.store.setAccessToken(refreshData.accessToken);
        this.onRefreshedCallback?.(refreshData);
        return refreshData.accessToken;
      } catch {
        this.store.clear();
        this.onSessionExpiredCallback?.();
        return null;
      } finally {
        this.inFlightRefresh = null;
      }
    })();

    return this.inFlightRefresh;
  }

  async request<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
    return this.requestInternal<T>(path, options, false);
  }

  async requestBlob(
    path: string,
    options: ApiRequestOptions = {}
  ): Promise<{ blob: Blob; contentType: string; contentDisposition?: string | null }> {
    return this.requestBlobInternal(path, options, false);
  }

  private async requestBlobInternal(
    path: string,
    options: ApiRequestOptions,
    hasRetried: boolean
  ): Promise<{ blob: Blob; contentType: string; contentDisposition?: string | null }> {
    const res = await this.executeFetch(path, {
      ...options,
      headers: {
        Accept: "*/*",
        ...(options.headers ?? {}),
      },
    });
    if (res.ok) {
      const blob = await res.blob();
      return {
        blob,
        contentType: res.headers.get("content-type") ?? blob.type ?? "application/octet-stream",
        contentDisposition: res.headers.get("content-disposition"),
      };
    }

    const canAttemptRefresh =
      res.status === 401 &&
      !hasRetried &&
      !options.skipAuthRefresh &&
      !options.bearerToken &&
      options.requiresAuth !== false &&
      !shouldSkipRefreshForPath(path);

    if (canAttemptRefresh) {
      const nextAccessToken = await this.refreshAccessToken();
      if (nextAccessToken) {
        return this.requestBlobInternal(path, options, true);
      }
    }

    const payload = await this.parseJsonSafely(res);
    throw normalizeHttpApiError(res.status, payload, res.headers.get("retry-after"));
  }

  private async requestInternal<T>(
    path: string,
    options: ApiRequestOptions,
    hasRetried: boolean
  ): Promise<T> {
    const method = (options.method ?? "GET").toUpperCase();
    const res = await this.executeFetch(path, options);
    const payload = await this.parseJsonSafely(res);

    if (res.ok) {
      return payload as T;
    }

    const canAttemptRefresh =
      res.status === 401 &&
      !hasRetried &&
      !options.skipAuthRefresh &&
      !options.bearerToken &&
      options.requiresAuth !== false &&
      !shouldSkipRefreshForPath(path);

    if (canAttemptRefresh) {
      const nextAccessToken = await this.refreshAccessToken();
      if (!nextAccessToken) {
        throw normalizeHttpApiError(
          res.status,
          payload,
          res.headers.get("retry-after")
        );
      }

      const allowRetryMethod =
        options.retryAfterRefresh ?? IDEMPOTENT_METHODS.has(method);
      if (allowRetryMethod) {
        return this.requestInternal<T>(path, options, true);
      }
    }

    throw normalizeHttpApiError(
      res.status,
      payload,
      res.headers.get("retry-after")
    );
  }

  private async executeFetch(
    path: string,
    options: ApiRequestOptions
  ): Promise<Response> {
    const method = (options.method ?? "GET").toUpperCase();
    const headers: Record<string, string> = {
      Accept: "application/json",
      ...(options.headers ?? {}),
    };

    if (
      path.startsWith("/api/auth/refresh") ||
      path.startsWith("/api/auth/logout")
    ) {
      headers["X-Requested-With"] = "XMLHttpRequest";
    }

    const bearer =
      options.bearerToken ??
      (options.requiresAuth === false ? null : this.store.getAccessToken());
    if (bearer) {
      headers["Authorization"] = `Bearer ${bearer}`;
    }

    let serializedBody: BodyInit | undefined;
    if (options.body !== undefined) {
      if (typeof FormData !== "undefined" && options.body instanceof FormData) {
        serializedBody = options.body;
      } else {
        headers["Content-Type"] = "application/json";
        serializedBody = JSON.stringify(options.body);
      }
    }

    const targetUrl = path.startsWith("http")
      ? path
      : `${this.baseUrl}${path.startsWith("/") ? path : `/${path}`}`;

    try {
      return await this.fetchImpl(targetUrl, {
        method,
        headers,
        body: serializedBody,
        credentials: "include",
        cache: "no-store",
        signal: options.signal,
      });
    } catch (error) {
      if (error instanceof ApiError) {
        throw error;
      }
      throw normalizeNetworkError();
    }
  }

  private async parseJsonSafely(res: Response): Promise<unknown> {
    if (res.status === 204) {
      return null;
    }
    const contentType = res.headers.get("content-type") ?? "";
    const text = await res.text().catch(() => "");
    if (!text) {
      return null;
    }
    if (contentType.includes("application/json") || text.startsWith("{") || text.startsWith("[")) {
      try {
        return JSON.parse(text);
      } catch {
        return null;
      }
    }
    return { message: text };
  }
}

export function createApiClient(config?: ApiClientConfig): ApiClient {
  return new ApiClient(config);
}

export const apiClient = new ApiClient();
