import type { Metadata } from "next";
import { cookies } from "next/headers";
import { AuthProvider } from "@/lib/auth/AuthContext";
import "./globals.css";
import {
  getMessages,
  LEGACY_LOCALE_COOKIE_NAME,
  LOCALE_COOKIE_NAME,
  resolveLocaleCookie,
} from "@/i18n/config";
import { I18nProvider } from "@/i18n/I18nProvider";

export async function generateMetadata(): Promise<Metadata> {
  const cookieStore = await cookies();
  const locale = resolveLocaleCookie(
    cookieStore.get(LOCALE_COOKIE_NAME)?.value,
    cookieStore.get(LEGACY_LOCALE_COOKIE_NAME)?.value
  );
  const msg = getMessages(locale);

  return {
    title: msg.metadata.title,
    description: msg.metadata.description,
    category: msg.metadata.category,
    icons: {
      icon: "/kisan_nexus_logo_transparent.png",
    },
    other: {
      tagline: msg.common.taglineSentence,
      subtitle: msg.common.taglineSentence,
    },
  };
}

export default async function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  const cookieStore = await cookies();
  const initialLocale = resolveLocaleCookie(
    cookieStore.get(LOCALE_COOKIE_NAME)?.value,
    cookieStore.get(LEGACY_LOCALE_COOKIE_NAME)?.value
  );

  return (
    <html lang={initialLocale}>
      <body>
        <AuthProvider>
          <I18nProvider initialLocale={initialLocale}>{children}</I18nProvider>
        </AuthProvider>
      </body>
    </html>
  );
}
