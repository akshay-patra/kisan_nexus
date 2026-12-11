"use client";

import Link from "next/link";
import {
  ArrowLeft,
  CalendarDays,
  CheckCircle2,
  IndianRupee,
  MapPin,
  Package,
  Scale,
} from "lucide-react";
import { useState } from "react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";

export default function AddFarmerSupply() {
  const [submitted, setSubmitted] = useState(false);
  const { translateProduce, translateQuality } = useI18n();
  const t = useTranslations("farmer.addSupply");
  const tCommon = useTranslations("common");

  if (submitted) {
    return (
      <div className="mx-auto max-w-2xl px-5 py-16 sm:px-8">
        <div className="rounded-2xl border border-emerald-100 bg-white p-8 text-center">

          <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-emerald-50">
            <CheckCircle2 className="h-8 w-8 text-emerald-600" />
          </div>

          <h1 className="mt-6 text-2xl font-bold">
            {t("successTitle")}
          </h1>

          <p className="mt-2 text-sm leading-6 text-slate-500">
            {t("successDescription")}
          </p>

          <div className="mt-8 flex flex-col justify-center gap-3 sm:flex-row">
            <Link
              href="/farmer/supply"
              className="rounded-xl bg-[#12372A] px-5 py-3 text-sm font-semibold text-white"
            >
              {t("viewMySupply")}
            </Link>

            <Link
              href="/farmer/matches"
              className="rounded-xl border border-slate-200 px-5 py-3 text-sm font-semibold text-slate-700"
            >
              {t("viewMatches")}
            </Link>
          </div>

        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl px-5 py-8 sm:px-8">

      <Link
        href="/farmer/supply"
        className="inline-flex items-center gap-2 text-sm font-medium text-slate-500 hover:text-slate-900"
      >
        <ArrowLeft className="h-4 w-4" />
        {t("backToSupply")}
      </Link>

      <div className="mt-6">
        <h1 className="text-3xl font-bold tracking-tight">
          {t("heading")}
        </h1>

        <p className="mt-2 text-sm text-slate-500">
          {t("subtitle")}
        </p>
      </div>

      <form
        onSubmit={(event) => {
          event.preventDefault();
          setSubmitted(true);
        }}
        className="mt-8 rounded-2xl border border-slate-200 bg-white p-6 sm:p-8"
      >

        <div className="grid gap-6 md:grid-cols-2">

          {/* Product */}
          <div className="md:col-span-2">
            <label className="mb-2 block text-sm font-medium">
              {t("produceLabel")}
            </label>

            <div className="relative">
              <Package className="absolute left-3 top-3.5 h-5 w-5 text-slate-400" />

              <select
                className="h-12 w-full appearance-none rounded-xl border border-slate-200 bg-white pl-11 pr-4 text-sm outline-none focus:border-emerald-500"
                defaultValue=""
              >
                <option value="" disabled>
                  {t("producePlaceholder")}
                </option>
                <option value="Tomato">{translateProduce("Tomato")}</option>
                <option value="Onion">{translateProduce("Onion")}</option>
                <option value="Potato">{translateProduce("Potato")}</option>
                <option value="Wheat">{translateProduce("Wheat")}</option>
                <option value="Rice">{translateProduce("Rice")}</option>
                <option value="Other">{translateProduce("Other")}</option>
              </select>
            </div>
          </div>

          {/* Quantity */}
          <div>
            <label className="mb-2 block text-sm font-medium">
              {t("quantityLabel")}
            </label>

            <div className="relative">
              <Scale className="absolute left-3 top-3.5 h-5 w-5 text-slate-400" />

              <input
                type="number"
                placeholder={t("quantityPlaceholder")}
                className="h-12 w-full rounded-xl border border-slate-200 pl-11 pr-16 text-sm outline-none focus:border-emerald-500"
              />

              <span className="absolute right-4 top-3.5 text-sm text-slate-400">
                {tCommon("units.kg")}
              </span>
            </div>
          </div>

          {/* Quality */}
          <div>
            <label className="mb-2 block text-sm font-medium">
              {t("qualityLabel")}
            </label>

            <select
              className="h-12 w-full rounded-xl border border-slate-200 bg-white px-4 text-sm outline-none focus:border-emerald-500"
              defaultValue=""
            >
              <option value="" disabled>
                {t("qualityPlaceholder")}
              </option>
              <option value="Grade A">{translateQuality("Grade A")}</option>
              <option value="Grade B">{translateQuality("Grade B")}</option>
              <option value="Grade C">{translateQuality("Grade C")}</option>
            </select>
          </div>

          {/* Price */}
          <div>
            <label className="mb-2 block text-sm font-medium">
              {t("priceLabel")}
            </label>

            <div className="relative">
              <IndianRupee className="absolute left-3 top-3.5 h-5 w-5 text-slate-400" />

              <input
                type="number"
                placeholder={t("pricePlaceholder")}
                className="h-12 w-full rounded-xl border border-slate-200 pl-11 pr-16 text-sm outline-none focus:border-emerald-500"
              />

              <span className="absolute right-4 top-3.5 text-sm text-slate-400">
                {tCommon("units.perKgSpaced")}
              </span>
            </div>
          </div>

          {/* Available date */}
          <div>
            <label className="mb-2 block text-sm font-medium">
              {t("availableDateLabel")}
            </label>

            <div className="relative">
              <CalendarDays className="absolute left-3 top-3.5 h-5 w-5 text-slate-400" />

              <input
                type="date"
                className="h-12 w-full rounded-xl border border-slate-200 pl-11 pr-4 text-sm outline-none focus:border-emerald-500"
              />
            </div>
          </div>

          {/* Location */}
          <div className="md:col-span-2">
            <label className="mb-2 block text-sm font-medium">
              {t("pickupLocationLabel")}
            </label>

            <div className="relative">
              <MapPin className="absolute left-3 top-3.5 h-5 w-5 text-slate-400" />

              <input
                type="text"
                placeholder={t("pickupLocationPlaceholder")}
                className="h-12 w-full rounded-xl border border-slate-200 pl-11 pr-4 text-sm outline-none focus:border-emerald-500"
              />
            </div>
          </div>

        </div>

        <div className="mt-8 rounded-xl bg-emerald-50 p-4">
          <p className="text-sm font-semibold text-emerald-900">
            {t("usageTitle")}
          </p>

          <p className="mt-1 text-xs leading-5 text-emerald-800">
            {t("usageDescription")}
          </p>
        </div>

        <div className="mt-8 flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">

          <Link
            href="/farmer/supply"
            className="rounded-xl border border-slate-200 px-5 py-3 text-center text-sm font-semibold text-slate-700"
          >
            {tCommon("actions.cancel")}
          </Link>

          <button
            type="submit"
            className="rounded-xl bg-[#12372A] px-6 py-3 text-sm font-semibold text-white"
          >
            {t("submit")}
          </button>

        </div>

      </form>
    </div>
  );
}
