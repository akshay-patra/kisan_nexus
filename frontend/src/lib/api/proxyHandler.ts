export interface ProxyHandlerDependencies {
  fetchImpl?: typeof fetch;
  backendBaseUrl?: string;
}

const ALLOWED_METHODS = new Set([
  "GET",
  "POST",
  "PUT",
  "PATCH",
  "DELETE",
  "OPTIONS",
  "HEAD",
]);

const FORWARDED_REQUEST_HEADERS = [
  "authorization",
  "content-type",
  "accept",
  "origin",
  "referer",
  "x-requested-with",
  "x-correlation-id",
  "cookie",
  "x-forwarded-for",
  "x-forwarded-host",
  "x-forwarded-proto",
];

const FORWARDED_RESPONSE_HEADERS = [
  "content-type",
  "content-disposition",
  "cache-control",
  "retry-after",
  "pragma",
  "x-correlation-id",
];

export function resolveBackendOrigin(explicitOrigin?: string): string {
  const candidate =
    explicitOrigin ||
    process.env.BACKEND_API_URL ||
    process.env.NEXT_PUBLIC_API_URL ||
    "http://localhost:8080";

  return candidate
    .trim()
    .replace(/\/api\/v\d+\/?$/, "")
    .replace(/\/+$/, "");
}

function readSetCookieHeaders(headers: Headers): string[] {
  const maybeHeaders = headers as Headers & {
    getSetCookie?: () => string[];
  };
  if (typeof maybeHeaders.getSetCookie === "function") {
    return maybeHeaders.getSetCookie();
  }
  const single = headers.get("set-cookie");
  return single ? [single] : [];
}

export async function forwardApiRequest(
  request: Request,
  pathSegments: string[],
  deps: ProxyHandlerDependencies = {}
): Promise<Response> {
  const method = request.method.toUpperCase();
  if (!ALLOWED_METHODS.has(method)) {
    return new Response(JSON.stringify({ message: "Method not allowed" }), {
      status: 405,
      headers: { "content-type": "application/json" },
    });
  }

  const sanitizedSegments = pathSegments.filter(
    (segment) => segment.length > 0 && segment !== "." && segment !== ".."
  );
  if (sanitizedSegments.length === 0) {
    return new Response(JSON.stringify({ message: "Not found" }), {
      status: 404,
      headers: { "content-type": "application/json" },
    });
  }

  const incomingUrl = new URL(request.url);
  const backendOrigin = resolveBackendOrigin(deps.backendBaseUrl);
  const targetUrl = `${backendOrigin}/api/${sanitizedSegments.join("/")}${incomingUrl.search}`;

  const outboundHeaders = new Headers();
  for (const name of FORWARDED_REQUEST_HEADERS) {
    const value = request.headers.get(name);
    if (value !== null) {
      outboundHeaders.set(name, value);
    }
  }

  const hasBody = method !== "GET" && method !== "HEAD";
  const bodyBuffer = hasBody ? await request.arrayBuffer() : undefined;
  const fetchFn = deps.fetchImpl ?? fetch;

  let backendResponse: Response;
  try {
    backendResponse = await fetchFn(targetUrl, {
      method,
      headers: outboundHeaders,
      body: bodyBuffer && bodyBuffer.byteLength > 0 ? bodyBuffer : undefined,
      redirect: "manual",
      cache: "no-store",
    });
  } catch {
    return new Response(
      JSON.stringify({
        message: "Authentication or API service is temporarily unavailable.",
      }),
      {
        status: 503,
        headers: { "content-type": "application/json" },
      }
    );
  }

  const responseHeaders = new Headers();
  for (const name of FORWARDED_RESPONSE_HEADERS) {
    const value = backendResponse.headers.get(name);
    if (value !== null) {
      responseHeaders.set(name, value);
    }
  }

  for (const cookieHeader of readSetCookieHeaders(backendResponse.headers)) {
    responseHeaders.append("set-cookie", cookieHeader);
  }

  const responseBuffer = await backendResponse.arrayBuffer();
  return new Response(responseBuffer.byteLength > 0 ? responseBuffer : null, {
    status: backendResponse.status,
    headers: responseHeaders,
  });
}
