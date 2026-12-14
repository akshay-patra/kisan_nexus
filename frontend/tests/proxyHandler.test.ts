import test from "node:test";
import assert from "node:assert/strict";
import { forwardApiRequest, resolveBackendOrigin } from "../src/lib/api/proxyHandler";

test("resolveBackendOrigin normalizes legacy /api/v1 and trailing slashes", () => {
  assert.equal(resolveBackendOrigin("https://kisan-nexus.onrender.com/"), "https://kisan-nexus.onrender.com");
  assert.equal(resolveBackendOrigin("http://localhost:8080/api/v1"), "http://localhost:8080");
});

test("proxy forwards Cookie, Origin, X-Requested-With and preserves multiple Set-Cookie headers", async () => {
  let capturedUrl = "";
  let capturedHeaders = new Headers();
  let capturedBody = "";

  const req = new Request("http://localhost:3000/api/auth/refresh?source=boot", {
    method: "POST",
    headers: {
      origin: "http://localhost:3000",
      "x-requested-with": "XMLHttpRequest",
      cookie: "KISAN_REFRESH_TOKEN=opaque_secret_cookie_value",
      authorization: "Bearer ignored",
      "content-type": "application/json",
    },
    body: JSON.stringify({ clientCheck: true }),
  });

  const proxied = await forwardApiRequest(req, ["auth", "refresh"], {
    backendBaseUrl: "http://127.0.0.1:8080",
    fetchImpl: async (url, init) => {
      capturedUrl = String(url);
      capturedHeaders = new Headers(init?.headers);
      capturedBody = init?.body ? Buffer.from(init.body as ArrayBuffer).toString("utf8") : "";

      const resHeaders = new Headers();
      resHeaders.set("content-type", "application/json");
      resHeaders.append(
        "set-cookie",
        "KISAN_REFRESH_TOKEN=rotated_value; Path=/api/auth; Max-Age=1209600; HttpOnly; Secure; SameSite=Lax"
      );
      resHeaders.append("set-cookie", "KN_HINT=1; Path=/; HttpOnly");
      return new Response(JSON.stringify({ accessToken: "new.jwt" }), {
        status: 200,
        headers: resHeaders,
      });
    },
  });

  assert.equal(capturedUrl, "http://127.0.0.1:8080/api/auth/refresh?source=boot");
  assert.equal(capturedHeaders.get("cookie"), "KISAN_REFRESH_TOKEN=opaque_secret_cookie_value");
  assert.equal(capturedHeaders.get("origin"), "http://localhost:3000");
  assert.equal(capturedHeaders.get("x-requested-with"), "XMLHttpRequest");
  assert.equal(capturedBody, '{"clientCheck":true}');

  assert.equal(proxied.status, 200);
  const setCookies = proxied.headers.getSetCookie();
  assert.equal(setCookies.length, 2);
  assert.match(setCookies[0], /KISAN_REFRESH_TOKEN=rotated_value/);
  assert.match(setCookies[0], /HttpOnly/);
  assert.match(setCookies[0], /SameSite=Lax/);
});

test("proxy returns 503 JSON without leaking backend internals when backend is unreachable", async () => {
  const req = new Request("http://localhost:3000/api/auth/login", {
    method: "POST",
    body: "{}",
  });

  const res = await forwardApiRequest(req, ["auth", "login"], {
    backendBaseUrl: "http://internal-secret-host:9999",
    fetchImpl: async () => {
      throw new Error("ECONNREFUSED http://internal-secret-host:9999");
    },
  });

  assert.equal(res.status, 503);
  const text = await res.text();
  assert.equal(text.includes("internal-secret-host"), false);
});

test("proxy forwards Content-Disposition header for attachment/proof downloads", async () => {
  const req = new Request("http://localhost:3000/api/buyer/stage7/orders/5/delivery-proof", {
    method: "GET",
  });

  const res = await forwardApiRequest(req, ["buyer", "stage7", "orders", "5", "delivery-proof"], {
    backendBaseUrl: "http://127.0.0.1:8080",
    fetchImpl: async () =>
      new Response(new Uint8Array([1, 2, 3]), {
        status: 200,
        headers: {
          "content-type": "image/jpeg",
          "content-disposition": 'inline; filename="delivery-proof-5.jpg"',
          "cache-control": "no-store",
        },
      }),
  });

  assert.equal(res.status, 200);
  assert.equal(res.headers.get("content-type"), "image/jpeg");
  assert.equal(res.headers.get("content-disposition"), 'inline; filename="delivery-proof-5.jpg"');
});
