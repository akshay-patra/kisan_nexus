"use client";

import Link from "next/link";
import {
  ArrowRight,
  CheckCircle2,
  IndianRupee,
  Package,
  Plus,
  Sparkles,
  TrendingUp,
  Truck,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";

const stats = [
  {
    key: "activeSupply",
    labelKey: "stats.activeSupply",
    value: "1,240 kg",
    isQuantity: true,
    changeKey: "stats.activeSupplyChange",
    icon: Package,
  },
  {
    key: "matchedOrders",
    labelKey: "stats.matchedOrders",
    value: "8",
    isQuantity: false,
    changeKey: "stats.matchedOrdersChange",
    icon: Sparkles,
  },
  {
    key: "estimatedEarnings",
    labelKey: "stats.estimatedEarnings",
    value: "₹42,800",
    isQuantity: false,
    changeKey: "stats.estimatedEarningsChange",
    icon: IndianRupee,
  },
  {
    key: "produceDelivered",
    labelKey: "stats.produceDelivered",
    value: "860 kg",
    isQuantity: true,
    changeKey: "stats.produceDeliveredChange",
    icon: Truck,
  },
];

const supplies = [
  {
    product: "Tomato",
    quantity: "500 kg",
    quality: "Grade A",
    price: "₹24/kg",
    status: "Matched",
  },
  {
    product: "Onion",
    quantity: "400 kg",
    quality: "Grade A",
    price: "₹28/kg",
    status: "Available",
  },
  {
    product: "Potato",
    quantity: "340 kg",
    quality: "Grade B",
    price: "₹21/kg",
    status: "Available",
  },
];

export default function FarmerDashboard() {
  const { authUser, formatCurrencyUnit, formatQuantity, translateProduce, translateQuality, translateStatus } = useI18n();
  const firstName = authUser?.fullName ? authUser.fullName.split(" ")[0] : "Ramesh";
  const t = useTranslations("farmer.dashboard");
  const tCommon = useTranslations("common");

  return (
    <div className="mx-auto max-w-7xl px-5 py-8 sm:px-8">

      {/* Welcome */}
      <div className="mb-8 flex flex-col justify-between gap-5 md:flex-row md:items-center">

        <div>
          <h1 className="mt-1 text-3xl font-bold tracking-tight text-slate-900">
            {t("greeting", { name: firstName })}
          </h1>

          <p className="mt-2 text-sm text-slate-500">
            {t("subtitle")}
          </p>
        </div>

        <Link
          href="/farmer/supply/add"
          className="inline-flex items-center justify-center gap-2 rounded-xl bg-[#12372A] px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-[#0d2b20]"
        >
          <Plus className="h-4 w-4" />
          {t("addSupply")}
        </Link>

      </div>

      {/* Stats */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">

        {stats.map((stat) => {
          const Icon = stat.icon;

          return (
            <div
              key={stat.key}
              className="rounded-2xl border border-slate-200 bg-white p-5"
            >
              <div className="flex items-start justify-between">

                <div>
                  <p className="text-sm text-slate-500">
                    {t(stat.labelKey)}
                  </p>

                  <p className="mt-2 text-2xl font-bold text-slate-900">
                    {stat.isQuantity ? formatQuantity(stat.value) : stat.value}
                  </p>
                </div>

                <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-emerald-50">
                  <Icon className="h-5 w-5 text-emerald-700" />
                </div>

              </div>

              <p className="mt-4 text-xs font-medium text-emerald-700">
                {t(stat.changeKey)}
              </p>
            </div>
          );
        })}

      </div>

      {/* Main grid */}
      <div className="mt-6 grid gap-6 xl:grid-cols-[1.5fr_1fr]">

        {/* Current Supply */}
        <section className="rounded-2xl border border-slate-200 bg-white">

          <div className="flex items-center justify-between border-b border-slate-100 p-5">

            <div>
              <h2 className="font-semibold text-slate-900">
                {t("currentSupplyTitle")}
              </h2>

              <p className="mt-1 text-xs text-slate-500">
                {t("currentSupplySubtitle")}
              </p>
            </div>

            <Link
              href="/farmer/supply"
              className="text-sm font-semibold text-emerald-700"
            >
              {tCommon("actions.viewAll")}
            </Link>

          </div>

          <div className="divide-y divide-slate-100">

            {supplies.map((supply) => (
              <div
                key={supply.product}
                className="flex flex-col gap-4 p-5 sm:flex-row sm:items-center sm:justify-between"
              >

                <div className="flex items-center gap-4">

                  <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-emerald-50">
                    <Package className="h-5 w-5 text-emerald-700" />
                  </div>

                  <div>
                    <p className="font-semibold text-slate-900">
                      {translateProduce(supply.product)}
                    </p>

                    <p className="mt-1 text-xs text-slate-500">
                      {formatQuantity(supply.quantity)} · {translateQuality(supply.quality)}
                    </p>
                  </div>

                </div>

                <div className="flex items-center justify-between gap-6 sm:justify-end">

                  <div>
                    <p className="text-sm font-semibold">
                      {formatCurrencyUnit(supply.price)}
                    </p>

                    <p className="text-xs text-slate-400">
                      {t("expectedPrice")}
                    </p>
                  </div>

                  <span
                    className={`rounded-full px-3 py-1 text-xs font-medium ${
                      supply.status === "Matched"
                        ? "bg-emerald-50 text-emerald-700"
                        : "bg-slate-100 text-slate-600"
                    }`}
                  >
                    {translateStatus(supply.status)}
                  </span>

                </div>

              </div>
            ))}

          </div>
        </section>

        {/* AI Match */}
        <section className="rounded-2xl bg-[#12372A] p-6 text-white">

          <div className="flex items-center gap-3">

            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-white/10">
              <Sparkles className="h-5 w-5 text-emerald-300" />
            </div>

            <div>
              <p className="font-semibold">
                {t("smartMatchTitle")}
              </p>

              <p className="text-xs text-emerald-200">
                {t("smartMatchSubtitle")}
              </p>
            </div>

          </div>

          <div className="mt-8">

            <p className="text-sm text-slate-300">
              {t("smartMatchIntro")}
            </p>

            <p className="mt-1 text-2xl font-bold">
              {t("smartMatchHighlight")}
            </p>

            <div className="mt-5 flex items-center gap-2">
              <div className="h-2 flex-1 overflow-hidden rounded-full bg-white/10">
                <div className="h-full w-[94%] rounded-full bg-emerald-400" />
              </div>

              <span className="text-sm font-bold text-emerald-300">
                94%
              </span>
            </div>

            <p className="mt-2 text-xs text-slate-400">
              {t("smartMatchReason")}
            </p>

          </div>

          <Link
            href="/farmer/matches"
            className="mt-8 flex items-center justify-between rounded-xl bg-white/10 px-4 py-3 text-sm font-semibold transition hover:bg-white/15"
          >
            {t("viewMatchDetails")}
            <ArrowRight className="h-4 w-4" />
          </Link>

        </section>
      </div>

      {/* Activity */}
      <section className="mt-6 rounded-2xl border border-slate-200 bg-white">

        <div className="border-b border-slate-100 p-5">
          <h2 className="font-semibold">
            {t("recentActivityTitle")}
          </h2>
        </div>

        <div className="divide-y divide-slate-100">

          <div className="flex items-start gap-4 p-5">
            <CheckCircle2 className="mt-0.5 h-5 w-5 text-emerald-600" />

            <div>
              <p className="text-sm font-medium">
                {t("activityMatchTitle")}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                {t("activityMatchMeta")}
              </p>
            </div>
          </div>

          <div className="flex items-start gap-4 p-5">
            <TrendingUp className="mt-0.5 h-5 w-5 text-emerald-600" />

            <div>
              <p className="text-sm font-medium">
                {t("activityForecastTitle")}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                {t("activityForecastMeta")}
              </p>
            </div>
          </div>

        </div>
      </section>

      {/* Prototype disclaimer */}
      <p className="mt-5 text-center text-xs text-slate-400">
        {t("prototypeDisclaimer")}
      </p>

    </div>
  );
}