import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { ApiClient } from "../src/lib/api/apiClient";
import { createAuthApi } from "../src/lib/auth/authApi";
import {
  getDashboardRouteForRole,
  getPortalPrefixForRole,
} from "../src/lib/auth/authRoutes";
import { createInMemoryTokenStore } from "../src/lib/auth/tokenStore";

function collectSourceFiles(dir: string): string[] {
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  const files: string[] = [];
  for (const entry of entries) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      files.push(...collectSourceFiles(full));
    } else if (entry.name.endsWith(".ts") || entry.name.endsWith(".tsx")) {
      files.push(full);
    }
  }
  return files;
}

test("startup session restoration exchanges HttpOnly cookie via /refresh then hydrates /me", async () => {
  const store = createInMemoryTokenStore();
  let refreshedOnce = false;

  const client = new ApiClient({
    baseUrl: "",
    tokenStore: store,
    fetchImpl: async (input, init) => {
      const url = String(input);
      const headers = new Headers(init?.headers);

      if (url === "/api/auth/refresh") {
        assert.equal(init?.method, "POST");
        assert.equal(init?.credentials, "include");
        assert.equal(headers.get("x-requested-with"), "XMLHttpRequest");
        refreshedOnce = true;
        return new Response(
          JSON.stringify({
            accessToken: "restored.access.jwt",
            tokenType: "Bearer",
            expiresIn: 900,
            selectedRole: {
              roleAccountId: 5,
              role: "FARMER",
              email: "farmer@example.com",
              emailVerified: true,
              profileCompleted: true,
            },
            message: "Session refreshed",
          }),
          { status: 200, headers: { "content-type": "application/json" } }
        );
      }

      if (url === "/api/auth/me") {
        assert.equal(headers.get("authorization"), "Bearer restored.access.jwt");
        return new Response(
          JSON.stringify({
            userId: 12,
            fullName: "Restored Farmer",
            mobileNumber: "+919876543210",
            email: "farmer@example.com",
            emailVerified: true,
            mobileVerified: false,
            identityStatus: "ACTIVE",
            selectedRole: {
              roleAccountId: 5,
              role: "FARMER",
              email: "farmer@example.com",
              emailVerified: true,
              profileCompleted: true,
            },
            availableRoles: [],
            authorities: ["ROLE_FARMER", "supply:create"],
          }),
          { status: 200, headers: { "content-type": "application/json" } }
        );
      }

      throw new Error(`Unexpected request: ${url}`);
    },
  });

  const api = createAuthApi(client);
  const restoredToken = await client.refreshAccessToken();
  assert.equal(refreshedOnce, true);
  assert.equal(restoredToken, "restored.access.jwt");

  const me = await api.getMe();
  assert.equal(me.userId, 12);
  assert.equal(me.selectedRole.role, "FARMER");
  assert.equal(getDashboardRouteForRole(me.selectedRole.role), "/farmer/dashboard");
});

test("session restoration failure returns null and leaves tokenStore cleared", async () => {
  const store = createInMemoryTokenStore();
  let expiredEvents = 0;
  let refreshAttempts = 0;

  const client = new ApiClient({
    baseUrl: "",
    tokenStore: store,
    onSessionExpired: () => {
      expiredEvents += 1;
    },
    fetchImpl: async () => {
      refreshAttempts += 1;
      return new Response(JSON.stringify({ message: "Refresh cookie missing" }), {
        status: 401,
        headers: { "content-type": "application/json" },
      });
    },
  });

  const restored = await client.refreshAccessToken();
  assert.equal(restored, null);
  assert.equal(refreshAttempts, 1);
  assert.equal(expiredEvents, 1);
  assert.equal(store.getAccessToken(), null);
});

test("static security scan ensures zero localStorage, sessionStorage, document.cookie, or token logging in frontend/src", () => {
  const srcRoot = path.resolve(__dirname, "..", "..", "src");
  const sourceFiles = collectSourceFiles(srcRoot);
  assert.ok(sourceFiles.length > 10, "Expected frontend source files");

  for (const filePath of sourceFiles) {
    const raw = fs.readFileSync(filePath, "utf8");
    const nonCommentLines = raw
      .split(/\r?\n/)
      .filter((line) => {
        const trimmed = line.trim();
        return !trimmed.startsWith("//") && !trimmed.startsWith("*");
      })
      .join("\n");

    assert.equal(
      /\blocalStorage\b/.test(nonCommentLines),
      false,
      `Forbidden localStorage reference in ${filePath}`
    );
    assert.equal(
      /\bsessionStorage\b/.test(nonCommentLines),
      false,
      `Forbidden sessionStorage reference in ${filePath}`
    );
    assert.equal(
      /\bdocument\.cookie\b/.test(nonCommentLines),
      false,
      `Forbidden document.cookie reference in ${filePath}`
    );
    assert.equal(
      /console\.(log|info|debug|warn|error)\([^)]*(accessToken|refreshToken|resetToken|password|otpCode)/i.test(
        nonCommentLines
      ),
      false,
      `Sensitive console logging in ${filePath}`
    );
  }
});

test("role portal prefixes remain isolated across roles", () => {
  assert.equal(getPortalPrefixForRole("FARMER"), "/farmer");
  assert.equal(getPortalPrefixForRole("BUYER"), "/buyer");
  assert.equal(getPortalPrefixForRole("FPO"), "/fpo");
  assert.equal(getPortalPrefixForRole("ADMIN"), "/admin");
  assert.notEqual(getDashboardRouteForRole("BUYER"), getDashboardRouteForRole("FARMER"));
});
