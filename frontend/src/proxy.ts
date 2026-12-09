import { NextRequest, NextResponse } from "next/server";
import {
  isValidLocale,
  LEGACY_LOCALE_COOKIE_NAME,
  LOCALE_COOKIE_MAX_AGE_SECONDS,
  LOCALE_COOKIE_NAME,
  normalizeLocale,
} from "@/i18n/config";

export function proxy(request: NextRequest) {
  const rawPrimary = request.cookies.get(LOCALE_COOKIE_NAME)?.value;
  const rawLegacy = request.cookies.get(LEGACY_LOCALE_COOKIE_NAME)?.value;

  const hasPrimary = rawPrimary !== undefined;
  const primaryValid = isValidLocale(rawPrimary);
  const legacyValid = isValidLocale(rawLegacy);

  const resolvedLocale = primaryValid
    ? normalizeLocale(rawPrimary)
    : legacyValid
      ? normalizeLocale(rawLegacy)
      : "en";

  const requestHeaders = new Headers(request.headers);
  requestHeaders.set("x-kisan-locale", resolvedLocale);

  const response = NextResponse.next({
    request: {
      headers: requestHeaders,
    },
  });

  const isHttps =
    request.nextUrl.protocol === "https:" ||
    request.headers.get("x-forwarded-proto") === "https";

  // Reject tampered or unsupported cookie values safely rather than trusting arbitrary values.
  if (hasPrimary && !primaryValid) {
    response.cookies.delete(LOCALE_COOKIE_NAME);
  }

  // Migrate legacy Phase 2 cookie seamlessly into canonical NEXT_LOCALE while preserving path & query params.
  if (!hasPrimary && legacyValid) {
    response.cookies.set(LOCALE_COOKIE_NAME, resolvedLocale, {
      path: "/",
      maxAge: LOCALE_COOKIE_MAX_AGE_SECONDS,
      sameSite: "lax",
      secure: isHttps,
      httpOnly: false,
    });
    response.cookies.delete(LEGACY_LOCALE_COOKIE_NAME);
  }

  return response;
}

export const config = {
  matcher: ["/((?!api|_next/static|_next/image|favicon.ico|.*\\..*).*)"],
};
