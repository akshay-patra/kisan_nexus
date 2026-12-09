"use client";

import { useTranslations } from "@/i18n/I18nProvider";

export default function AdminUsers() {
  const t = useTranslations("admin.users");

  return (
    <div className="p-8">
      <h1 className="text-2xl font-bold mb-4">{t("heading")}</h1>
      <p className="text-gray-600">{t("subtitle")}</p>
    </div>
  );
}
