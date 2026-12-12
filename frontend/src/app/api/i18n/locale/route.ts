import { cookies } from "next/headers";
import { NextResponse } from "next/server";
import {
  DEFAULT_LOCALE,
  isValidLocale,
  LEGACY_LOCALE_COOKIE_NAME,
  LOCALE_COOKIE_MAX_AGE_SECONDS,
  LOCALE_COOKIE_NAME,
  resolveLocaleCookie,
} from "@/i18n/config";

export async function GET() {
  const cookieStore = await cookies();
  const locale = resolveLocaleCookie(
    cookieStore.get(LOCALE_COOKIE_NAME)?.value,
    cookieStore.get(LEGACY_LOCALE_COOKIE_NAME)?.value
  );
  return NextResponse.json({ locale });
}

export async function POST(request: Request) {
  const body = (await request.json().catch(() => null)) as {
    locale?: unknown;
  } | null;
  if (!body || !isValidLocale(body.locale)) {
    return NextResponse.json(
      { message: "Invalid locale", locale: DEFAULT_LOCALE },
      { status: 400 }
    );
  }

  const locale = body.locale.trim();
  const secure =
    request.headers.get("x-forwarded-proto") === "https" ||
    process.env.NODE_ENV === "production";

  const response = NextResponse.json({ locale });
  response.cookies.set(LOCALE_COOKIE_NAME, locale, {
    path: "/",
    maxAge: LOCALE_COOKIE_MAX_AGE_SECONDS,
    sameSite: "lax",
    secure,
    httpOnly: false,
  });
  response.cookies.set(LEGACY_LOCALE_COOKIE_NAME, "", {
    path: "/",
    maxAge: 0,
    sameSite: "lax",
    secure,
    httpOnly: false,
  });
  return response;
}
