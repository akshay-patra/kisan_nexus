// export default function FpoDashboard() {
//   return (
//     <div className="p-8">
//       <h1 className="text-2xl font-bold mb-4">FPO Dashboard</h1>
//       <p className="text-gray-600">Overview of FPO activities.</p>
//     </div>
//   );
// }


"use client";

import Link from "next/link";
import {
  ArrowUpRight,
  BrainCircuit,
  Layers3,
  Package,
  Plus,
  Sprout,
  Users,
  TrendingUp,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";

const stats = [
  {
    key: "memberFarmers",
    titleKey: "stats.memberFarmers",
    value: "128",
    formatType: "none" as const,
    descriptionKey: "stats.memberFarmersDesc",
    icon: Users,
  },
  {
    key: "availableSupply",
    titleKey: "stats.availableSupply",
    value: "18.4T",
    formatType: "quantity" as const,
    descriptionKey: "stats.availableSupplyDesc",
    icon: Layers3,
  },
  {
    key: "activeOrders",
    titleKey: "stats.activeOrders",
    value: "14",
    formatType: "none" as const,
    descriptionKey: "stats.activeOrdersDesc",
    icon: Package,
  },
  {
    key: "farmerEarnings",
    titleKey: "stats.farmerEarnings",
    value: "₹12.4L",
    formatType: "currency" as const,
    descriptionKey: "stats.farmerEarningsDesc",
    icon: TrendingUp,
  },
];

const aggregations = [
  {
    crop: "Tomatoes",
    farmers: 18,
    quantity: "4,500 kg",
    demand: "4,000 kg",
    match: 96,
    status: "Ready",
  },
  {
    crop: "Onions",
    farmers: 24,
    quantity: "6,800 kg",
    demand: "8,000 kg",
    match: 91,
    status: "Partial",
  },
  {
    crop: "Potatoes",
    farmers: 15,
    quantity: "3,200 kg",
    demand: "3,000 kg",
    match: 89,
    status: "Ready",
  },
];

const orders = [
  {
    id: "FPO-ORD-1048",
    buyer: "FreshMart Retail",
    product: "Tomatoes",
    quantity: "4,000 kg",
    value: "₹1.12L",
    status: "AGGREGATING",
    delivery: "12 Sep 2026",
  },
  {
    id: "FPO-ORD-1041",
    buyer: "Metro Foods",
    product: "Onions",
    quantity: "6,000 kg",
    value: "₹1.44L",
    status: "CONFIRMED",
    delivery: "14 Sep 2026",
  },
  {
    id: "FPO-ORD-1037",
    buyer: "CityFresh",
    product: "Potatoes",
    quantity: "3,000 kg",
    value: "₹63,000",
    status: "DISPATCHED",
    delivery: "11 Sep 2026",
  },
];

export default function FpoDashboard() {
  const { authUser, formatCurrencyUnit, formatDate, formatQuantity, translateProduce } = useI18n();
  const orgShortName = authUser?.role === "FPO" && authUser.fullName ? authUser.fullName : "Kisan Samruddhi";
  const t = useTranslations("fpo.dashboard");
  const tCommon = useTranslations("common");

  return (
    <div className="min-h-screen bg-slate-50">
      {/* Header */}
      <header className="border-b border-slate-200 bg-white">
        <div className="flex flex-col gap-4 px-6 py-5 md:flex-row md:items-center md:justify-between lg:px-8">
          <div>
            <p className="text-sm font-medium text-green-600">
              {t("eyebrow")}
            </p>

            <h1 className="mt-1 text-2xl font-bold text-slate-900 md:text-3xl">
              {t("greeting", { name: orgShortName })}
            </h1>

            <p className="mt-1 text-sm text-slate-500">
              {t("subtitle")}
            </p>
          </div>

          <Link
            href="/fpo/aggregation"
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-green-600 px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-green-700"
          >
            <Plus className="h-4 w-4" />
            {t("newAggregation")}
          </Link>
        </div>
      </header>

      <div className="space-y-8 px-6 py-6 lg:px-8">
        {/* KPIs */}
        <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {stats.map((stat) => {
            const Icon = stat.icon;

            return (
              <div
                key={stat.key}
                className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
              >
                <div className="flex items-start justify-between">
                  <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-green-50 text-green-600">
                    <Icon className="h-5 w-5" />
                  </div>

                  <ArrowUpRight className="h-4 w-4 text-slate-400" />
                </div>

                <p className="mt-5 text-sm font-medium text-slate-500">
                  {t(stat.titleKey)}
                </p>

                <p className="mt-1 text-2xl font-bold text-slate-900">
                  {stat.formatType === "quantity"
                    ? formatQuantity(stat.value)
                    : stat.formatType === "currency"
                      ? formatCurrencyUnit(stat.value)
                      : stat.value}
                </p>

                <p className="mt-1 text-xs font-medium text-green-600">
                  {t(stat.descriptionKey)}
                </p>
              </div>
            );
          })}
        </section>

        {/* Aggregation + Intelligence */}
        <section className="grid gap-6 xl:grid-cols-3">
          {/* Aggregation */}
          <div className="rounded-2xl border border-slate-200 bg-white shadow-sm xl:col-span-2">
            <div className="flex items-center justify-between border-b border-slate-200 px-6 py-5">
              <div>
                <div className="flex items-center gap-2">
                  <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-green-50 text-green-600">
                    <Layers3 className="h-5 w-5" />
                  </div>

                  <h2 className="text-lg font-bold text-slate-900">
                    {t("activeAggregationsTitle")}
                  </h2>
                </div>

                <p className="mt-1 text-sm text-slate-500">
                  {t("activeAggregationsSubtitle")}
                </p>
              </div>

              <Link
                href="/fpo/aggregation"
                className="text-sm font-semibold text-green-600 hover:text-green-700"
              >
                {tCommon("actions.viewAllArrow")}
              </Link>
            </div>

            <div className="divide-y divide-slate-100">
              {aggregations.map((item) => (
                <div
                  key={item.crop}
                  className="p-6 transition hover:bg-slate-50"
                >
                  <div className="flex flex-col gap-5 md:flex-row md:items-center md:justify-between">
                    <div className="flex items-start gap-4">
                      <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-green-100 text-2xl">
                        {item.crop === "Tomatoes"
                          ? "🍅"
                          : item.crop === "Onions"
                            ? "🧅"
                            : "🥔"}
                      </div>

                      <div>
                        <div className="flex items-center gap-2">
                          <h3 className="font-semibold text-slate-900">
                            {translateProduce(item.crop)}
                          </h3>

                          <StatusBadge status={item.status} />
                        </div>

                        <p className="mt-1 text-sm text-slate-500">
                          {t("farmersContributing", { count: item.farmers })}
                        </p>

                        <div className="mt-2 flex flex-wrap gap-3 text-xs text-slate-500">
                          <span>
                            {t("supplyInline")}{" "}
                            <strong className="text-slate-700">
                              {formatQuantity(item.quantity)}
                            </strong>
                          </span>

                          <span>
                            {t("demandInline")}{" "}
                            <strong className="text-slate-700">
                              {formatQuantity(item.demand)}
                            </strong>
                          </span>
                        </div>
                      </div>
                    </div>

                    <div className="flex items-center gap-5">
                      <div className="text-right">
                        <p className="text-xs text-slate-500">
                          {t("matchLabel")}
                        </p>

                        <p className="text-lg font-bold text-green-600">
                          {item.match}%
                        </p>
                      </div>

                      <Link
                        href="/fpo/aggregation"
                        className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:border-green-300 hover:text-green-700"
                      >
                        {t("manageAction")}
                      </Link>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Intelligence */}
          <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-purple-50 text-purple-600">
              <BrainCircuit className="h-5 w-5" />
            </div>

            <h2 className="mt-4 text-lg font-bold text-slate-900">
              {t("intelligenceTitle")}
            </h2>

            <p className="mt-1 text-sm text-slate-500">
              {t("intelligenceSubtitle")}
            </p>

            <div className="mt-6 space-y-4">
              <Insight
                title={t("insights.tomatoRisingTitle")}
                text={t("insights.tomatoRisingText")}
              />

              <Insight
                title={t("insights.onionShortageTitle")}
                text={t("insights.onionShortageText")}
              />

              <Insight
                title={t("insights.routeOppTitle")}
                text={t("insights.routeOppText")}
              />
            </div>

            <Link
              href="/fpo/forecasting"
              className="mt-6 flex items-center justify-center gap-2 rounded-xl bg-slate-900 px-4 py-3 text-sm font-semibold text-white hover:bg-slate-800"
            >
              {t("viewForecast")}
              <ArrowUpRight className="h-4 w-4" />
            </Link>
          </div>
        </section>

        {/* Orders */}
        <section className="rounded-2xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-6 py-5">
            <div>
              <h2 className="text-lg font-bold text-slate-900">
                {t("recentOrdersTitle")}
              </h2>

              <p className="mt-1 text-sm text-slate-500">
                {t("recentOrdersSubtitle")}
              </p>
            </div>

            <Link
              href="/fpo/orders"
              className="text-sm font-semibold text-green-600"
            >
              {tCommon("actions.viewAllArrow")}
            </Link>
          </div>

          <div className="hidden overflow-x-auto md:block">
            <table className="w-full">
              <thead>
                <tr className="border-b border-slate-100 text-left text-xs font-semibold uppercase tracking-wide text-slate-500">
                  <th className="px-6 py-4">{t("columns.order")}</th>
                  <th className="px-6 py-4">{t("columns.buyer")}</th>
                  <th className="px-6 py-4">{t("columns.product")}</th>
                  <th className="px-6 py-4">{t("columns.quantity")}</th>
                  <th className="px-6 py-4">{t("columns.value")}</th>
                  <th className="px-6 py-4">{t("columns.status")}</th>
                  <th className="px-6 py-4">{t("columns.delivery")}</th>
                </tr>
              </thead>

              <tbody className="divide-y divide-slate-100">
                {orders.map((order) => (
                  <tr
                    key={order.id}
                    className="text-sm hover:bg-slate-50"
                  >
                    <td className="px-6 py-5 font-semibold text-slate-900">
                      {order.id}
                    </td>

                    <td className="px-6 py-5 text-slate-600">
                      {order.buyer}
                    </td>

                    <td className="px-6 py-5 text-slate-600">
                      {translateProduce(order.product)}
                    </td>

                    <td className="px-6 py-5 text-slate-600">
                      {formatQuantity(order.quantity)}
                    </td>

                    <td className="px-6 py-5 font-semibold text-slate-900">
                      {formatCurrencyUnit(order.value)}
                    </td>

                    <td className="px-6 py-5">
                      <StatusBadge status={order.status} />
                    </td>

                    <td className="px-6 py-5 text-slate-600">
                      {formatDate(order.delivery)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="divide-y divide-slate-100 md:hidden">
            {orders.map((order) => (
              <div key={order.id} className="p-5">
                <div className="flex items-start justify-between">
                  <div>
                    <p className="font-semibold text-slate-900">
                      {order.id}
                    </p>

                    <p className="mt-1 text-sm text-slate-500">
                      {translateProduce(order.product)} · {formatQuantity(order.quantity)}
                    </p>
                  </div>

                  <StatusBadge status={order.status} />
                </div>

                <div className="mt-4 grid grid-cols-2 gap-3 text-sm">
                  <div>
                    <p className="text-xs text-slate-500">{t("columns.buyer")}</p>
                    <p className="mt-1 font-medium">
                      {order.buyer}
                    </p>
                  </div>

                  <div>
                    <p className="text-xs text-slate-500">{t("columns.value")}</p>
                    <p className="mt-1 font-semibold">
                      {formatCurrencyUnit(order.value)}
                    </p>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </section>

        {/* Bottom CTA */}
        <section className="rounded-2xl bg-green-700 p-6 text-white shadow-sm md:p-8">
          <div className="flex flex-col gap-6 md:flex-row md:items-center md:justify-between">
            <div>
              <div className="flex items-center gap-2">
                <Sprout className="h-5 w-5" />

                <p className="text-sm font-semibold text-green-100">
                  {t("ctaEyebrow")}
                </p>
              </div>

              <h2 className="mt-2 text-xl font-bold md:text-2xl">
                {t("ctaTitle")}
              </h2>

              <p className="mt-2 max-w-2xl text-sm leading-6 text-green-100">
                {t("ctaDescription")}
              </p>
            </div>

            <Link
              href="/fpo/farmers"
              className="inline-flex shrink-0 items-center justify-center gap-2 rounded-xl bg-white px-5 py-3 text-sm font-semibold text-green-700 hover:bg-green-50"
            >
              {t("manageFarmers")}
              <ArrowUpRight className="h-4 w-4" />
            </Link>
          </div>
        </section>
      </div>
    </div>
  );
}

function StatusBadge({ status }: { status: string }) {
  const { translateStatus } = useI18n();
  const styles: Record<string, string> = {
    Ready: "bg-green-50 text-green-700",
    Partial: "bg-amber-50 text-amber-700",
    CONFIRMED: "bg-amber-50 text-amber-700",
    AGGREGATING: "bg-purple-50 text-purple-700",
    DISPATCHED: "bg-blue-50 text-blue-700",
  };

  return (
    <span
      className={`rounded-full px-2.5 py-1 text-[10px] font-bold ${
        styles[status] ?? "bg-slate-100 text-slate-600"
      }`}
    >
      {translateStatus(status)}
    </span>
  );
}

function Insight({
  title,
  text,
}: {
  title: string;
  text: string;
}) {
  return (
    <div className="rounded-xl border border-slate-100 bg-slate-50 p-4">
      <p className="text-sm font-semibold text-slate-900">
        {title}
      </p>

      <p className="mt-1 text-xs leading-5 text-slate-500">
        {text}
      </p>
    </div>
  );
}