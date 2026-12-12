import test from "node:test";
import assert from "node:assert/strict";
import { ApiClient } from "../src/lib/api/apiClient";
import { ApiError } from "../src/lib/api/apiError";
import { createInMemoryTokenStore } from "../src/lib/auth/tokenStore";

function jsonResponse(
  status: number,
  body: unknown,
  headers: Record<string, string> = {}
): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json",
      ...headers,
    },
  });
}

test("tokenStore keeps access token in memory only", () => {
  const store = createInMemoryTokenStore();
  assert.equal(store.getAccessToken(), null);
  store.setAccessToken("  jwt.token.value  ");
  assert.equal(store.getAccessToken(), "jwt.token.value");
  store.clear();
  assert.equal(store.getAccessToken(), null);
  assert.equal("localStorage" in globalThis, false);
  assert.equal("sessionStorage" in globalThis, false);
});

test("attaches Bearer token and retries GET once after single-flight 401 refresh", async () => {
  const store = createInMemoryTokenStore();
  store.setAccessToken("expired.jwt");

  const calls: Array<{ url: string; auth: string | null; csrf: string | null; creds: RequestCredentials | undefined }> = [];
  let refreshCount = 0;

  const client = new ApiClient({
    baseUrl: "",
    tokenStore: store,
    fetchImpl: async (input, init) => {
      const url = String(input);
      const headers = new Headers(init?.headers);
      calls.push({
        url,
        auth: headers.get("authorization"),
        csrf: headers.get("x-requested-with"),
        creds: init?.credentials,
      });

      if (url === "/api/auth/me") {
        if (headers.get("authorization") === "Bearer expired.jwt") {
          return jsonResponse(401, { message: "Token expired" });
        }
        return jsonResponse(200, { userId: 42, fullName: "Ramesh Patil" });
      }

      if (url === "/api/auth/refresh") {
        refreshCount += 1;
        return jsonResponse(200, {
          accessToken: "fresh.jwt",
          tokenType: "Bearer",
          expiresIn: 900,
        });
      }

      throw new Error(`Unexpected URL: ${url}`);
    },
  });

  const me = await client.request<{ userId: number; fullName: string }>("/api/auth/me", {
    method: "GET",
  });

  assert.equal(me.userId, 42);
  assert.equal(store.getAccessToken(), "fresh.jwt");
  assert.equal(refreshCount, 1);
  assert.equal(calls.length, 3);
  assert.equal(calls[0].auth, "Bearer expired.jwt");
  assert.equal(calls[1].url, "/api/auth/refresh");
  assert.equal(calls[1].csrf, "XMLHttpRequest");
  assert.equal(calls[1].creds, "include");
  assert.equal(calls[2].auth, "Bearer fresh.jwt");
});

test("concurrent 401 responses share one single-flight refresh operation", async () => {
  const store = createInMemoryTokenStore();
  store.setAccessToken("stale.jwt");

  let refreshCount = 0;

  const client = new ApiClient({
    baseUrl: "",
    tokenStore: store,
    fetchImpl: async (input, init) => {
      const url = String(input);
      const headers = new Headers(init?.headers);

      if (url === "/api/auth/refresh") {
        refreshCount += 1;
        await new Promise((r) => setTimeout(r, 25));
        return jsonResponse(200, { accessToken: "rotated.jwt", expiresIn: 900 });
      }

      if (headers.get("authorization") === "Bearer stale.jwt") {
        return jsonResponse(401, { message: "Expired" });
      }

      return jsonResponse(200, { path: url });
    },
  });

  const [r1, r2, r3] = await Promise.all([
    client.request<{ path: string }>("/api/auth/me"),
    client.request<{ path: string }>("/api/farmer/profile"),
    client.request<{ path: string }>("/api/orders/my"),
  ]);

  assert.equal(refreshCount, 1);
  assert.equal(r1.path, "/api/auth/me");
  assert.equal(r2.path, "/api/farmer/profile");
  assert.equal(r3.path, "/api/orders/my");
});

test("does not retry infinitely, does not refresh on 403, and clears state on refresh failure", async () => {
  const store = createInMemoryTokenStore();
  store.setAccessToken("old.jwt");
  let sessionExpiredCalls = 0;
  let refreshCount = 0;

  const client = new ApiClient({
    baseUrl: "",
    tokenStore: store,
    onSessionExpired: () => {
      sessionExpiredCalls += 1;
    },
    fetchImpl: async (input) => {
      const url = String(input);
      if (url === "/api/auth/refresh") {
        refreshCount += 1;
        return jsonResponse(401, { message: "Refresh revoked" });
      }
      if (url === "/api/admin/users") {
        return jsonResponse(403, { message: "Access denied" });
      }
      return jsonResponse(401, { message: "Unauthorized" });
    },
  });

  // 403 must NOT trigger refresh
  await assert.rejects(
    () => client.request("/api/admin/users"),
    (err: unknown) => err instanceof ApiError && err.status === 403 && err.code === "FORBIDDEN"
  );
  assert.equal(refreshCount, 0);

  // 401 -> refresh fails -> clears token + fires onSessionExpired once, no infinite recursion
  await assert.rejects(
    () => client.request("/api/auth/me"),
    (err: unknown) => err instanceof ApiError && err.status === 401
  );
  assert.equal(refreshCount, 1);
  assert.equal(sessionExpiredCalls, 1);
  assert.equal(store.getAccessToken(), null);
});

test("non-idempotent POST does not auto-retry unless retryAfterRefresh is enabled, preserving body and headers", async () => {
  const store = createInMemoryTokenStore();
  store.setAccessToken("old.jwt");

  const capturedBodies: string[] = [];
  const capturedCustomHeaders: Array<string | null> = [];

  const client = new ApiClient({
    baseUrl: "",
    tokenStore: store,
    fetchImpl: async (input, init) => {
      const url = String(input);
      const headers = new Headers(init?.headers);
      if (url === "/api/auth/refresh") {
        return jsonResponse(200, { accessToken: "new.jwt" });
      }
      capturedBodies.push(String(init?.body ?? ""));
      capturedCustomHeaders.push(headers.get("Idempotency-Key"));

      if (headers.get("authorization") === "Bearer old.jwt") {
        return jsonResponse(401, { message: "Expired" });
      }
      return jsonResponse(201, { orderId: 99 });
    },
  });

  // Default POST does NOT auto-retry
  await assert.rejects(
    () => client.request("/api/orders", { method: "POST", body: { qty: 10 } }),
    (err: unknown) => err instanceof ApiError && err.status === 401
  );
  assert.equal(capturedBodies.length, 1);

  // Reset stale token and opt into safe retry with custom header + body preserved
  store.setAccessToken("old.jwt");
  capturedBodies.length = 0;
  capturedCustomHeaders.length = 0;

  const created = await client.request<{ orderId: number }>("/api/orders", {
    method: "POST",
    body: { qty: 25 },
    headers: { "Idempotency-Key": "idem-123" },
    retryAfterRefresh: true,
  });

  assert.equal(created.orderId, 99);
  assert.deepEqual(capturedBodies, ['{"qty":25}', '{"qty":25}']);
  assert.deepEqual(capturedCustomHeaders, ["idem-123", "idem-123"]);
});

test("normalizes 429 rate-limit Retry-After and network failures", async () => {
  const rateLimitedClient = new ApiClient({
    baseUrl: "",
    fetchImpl: async () =>
      jsonResponse(
        429,
        { message: "Too many attempts" },
        { "retry-after": "59" }
      ),
  });

  await assert.rejects(
    () => rateLimitedClient.request("/api/auth/login", { method: "POST", requiresAuth: false }),
    (err: unknown) =>
      err instanceof ApiError &&
      err.status === 429 &&
      err.code === "RATE_LIMITED" &&
      err.retryAfterSeconds === 59
  );

  const offlineClient = new ApiClient({
    baseUrl: "",
    fetchImpl: async () => {
      throw new TypeError("Failed to fetch");
    },
  });

  await assert.rejects(
    () => offlineClient.request("/api/auth/me", { requiresAuth: false }),
    (err: unknown) => err instanceof ApiError && err.code === "NETWORK_ERROR"
  );
});
