// export default function CreateBuyerRequirement() {
//   return (
//     <div className="p-8">
//       <h1 className="text-2xl font-bold mb-4">Create Requirement</h1>
//       <p className="text-gray-600">Post a new requirement.</p>
//     </div>
//   );
// }


"use client";

import Link from "next/link";
import { FormEvent, useState } from "react";
import {
  ArrowLeft,
  CheckCircle2,
  Info,
  MapPin,
  Package,
  Sparkles,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";

export default function CreateBuyerRequirement() {
  const [submitted, setSubmitted] = useState(false);
  const { translateProduce, translateQuality } = useI18n();
  const t = useTranslations("buyer.createRequirement");
  const tCommon = useTranslations("common");

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitted(true);
  }

  if (submitted) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-10 lg:px-8">
        <div className="mx-auto max-w-2xl">
          <div className="rounded-2xl border border-green-200 bg-white p-8 text-center shadow-sm">
            <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-green-100 text-green-600">
              <CheckCircle2 className="h-8 w-8" />
            </div>

            <h1 className="mt-5 text-2xl font-bold text-slate-900">
              {t("successTitle")}
            </h1>

            <p className="mx-auto mt-2 max-w-lg text-sm leading-6 text-slate-500">
              {t("successDescription")}
            </p>

            <div className="mt-6 rounded-xl bg-green-50 p-4 text-left">
              <div className="flex gap-3">
                <Sparkles className="mt-0.5 h-5 w-5 shrink-0 text-green-600" />

                <div>
                  <p className="font-semibold text-green-900">
                    {t("smartMatchingTitle")}
                  </p>

                  <p className="mt-1 text-sm text-green-800">
                    {t("smartMatchingDescription")}
                  </p>
                </div>
              </div>
            </div>

            <div className="mt-7 flex flex-col gap-3 sm:flex-row sm:justify-center">
              <Link
                href="/buyer/requirements"
                className="rounded-xl bg-green-600 px-5 py-3 text-sm font-semibold text-white hover:bg-green-700"
              >
                {t("viewRequirements")}
              </Link>

              <Link
                href="/buyer/marketplace"
                className="rounded-xl border border-slate-200 px-5 py-3 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                {t("browseMarketplace")}
              </Link>
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="px-6 py-5 lg:px-8">
          <Link
            href="/buyer/dashboard"
            className="inline-flex items-center gap-2 text-sm font-medium text-slate-500 hover:text-slate-900"
          >
            <ArrowLeft className="h-4 w-4" />
            {t("backToDashboard")}
          </Link>

          <div className="mt-5">
            <p className="text-sm font-medium text-green-600">
              {t("eyebrow")}
            </p>

            <h1 className="mt-1 text-2xl font-bold text-slate-900">
              {t("heading")}
            </h1>

            <p className="mt-1 text-sm text-slate-500">
              {t("subtitle")}
            </p>
          </div>
        </div>
      </header>

      <div className="px-6 py-8 lg:px-8">
        <form
          onSubmit={handleSubmit}
          className="mx-auto max-w-4xl space-y-6"
        >
          {/* Product */}
          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <div className="mb-6 flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-green-50 text-green-600">
                <Package className="h-5 w-5" />
              </div>

              <div>
                <h2 className="font-bold text-slate-900">
                  {t("productSectionTitle")}
                </h2>

                <p className="text-sm text-slate-500">
                  {t("productSectionSubtitle")}
                </p>
              </div>
            </div>

            <div className="grid gap-5 md:grid-cols-2">
              <Field label={t("productLabel")} required>
                <select
                  required
                  className="input"
                  defaultValue=""
                >
                  <option value="" disabled>
                    {t("productPlaceholder")}
                  </option>
                  <option value="Tomatoes">{translateProduce("Tomatoes")}</option>
                  <option value="Onions">{translateProduce("Onions")}</option>
                  <option value="Potatoes">{translateProduce("Potatoes")}</option>
                  <option value="Green Chilli">{translateProduce("Green Chilli")}</option>
                  <option value="Wheat">{translateProduce("Wheat")}</option>
                  <option value="Cauliflower">{translateProduce("Cauliflower")}</option>
                </select>
              </Field>

              <Field label={t("requiredQualityLabel")} required>
                <select
                  required
                  className="input"
                  defaultValue=""
                >
                  <option value="" disabled>
                    {t("requiredQualityPlaceholder")}
                  </option>
                  <option value="Premium">{translateQuality("Premium")}</option>
                  <option value="Grade A">{translateQuality("Grade A")}</option>
                  <option value="Grade B">{translateQuality("Grade B")}</option>
                </select>
              </Field>

              <Field label={t("quantityRequiredLabel")} required>
                <div className="flex">
                  <input
                    required
                    type="number"
                    min="1"
                    placeholder="1000"
                    className="input rounded-r-none"
                  />

                  <select className="w-28 rounded-r-xl border border-l-0 border-slate-200 bg-slate-50 px-3 text-sm font-medium text-slate-700 outline-none">
                    <option value="kg">{tCommon("units.kg")}</option>
                    <option value="tonnes">{tCommon("units.tonnes")}</option>
                  </select>
                </div>
              </Field>

              <Field label={t("targetPriceLabel")}>
                <div className="relative">
                  <span className="absolute left-4 top-1/2 -translate-y-1/2 text-sm text-slate-400">
                    ₹
                  </span>

                  <input
                    type="number"
                    min="0"
                    placeholder="30"
                    className="input pl-9"
                  />

                  <span className="absolute right-4 top-1/2 -translate-y-1/2 text-xs text-slate-400">
                    {tCommon("units.perKgSpaced")}
                  </span>
                </div>
              </Field>
            </div>
          </section>

          {/* Delivery */}
          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <div className="mb-6 flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-50 text-blue-600">
                <MapPin className="h-5 w-5" />
              </div>

              <div>
                <h2 className="font-bold text-slate-900">
                  {t("deliverySectionTitle")}
                </h2>

                <p className="text-sm text-slate-500">
                  {t("deliverySectionSubtitle")}
                </p>
              </div>
            </div>

            <div className="grid gap-5 md:grid-cols-2">
              <Field label={t("deliveryLocationLabel")} required>
                <input
                  required
                  type="text"
                  placeholder={t("deliveryLocationPlaceholder")}
                  className="input"
                />
              </Field>

              <Field label={t("requiredByLabel")} required>
                <input
                  required
                  type="date"
                  className="input"
                />
              </Field>
            </div>
          </section>

          {/* Additional */}
          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <h2 className="font-bold text-slate-900">
              {t("additionalTitle")}
            </h2>

            <p className="mt-1 text-sm text-slate-500">
              {t("additionalSubtitle")}
            </p>

            <textarea
              rows={5}
              placeholder={t("additionalPlaceholder")}
              className="mt-5 w-full rounded-xl border border-slate-200 px-4 py-3 text-sm outline-none focus:border-green-500"
            />
          </section>

          {/* Intelligence */}
          <section className="rounded-2xl border border-green-100 bg-green-50 p-5">
            <div className="flex gap-3">
              <Info className="mt-0.5 h-5 w-5 shrink-0 text-green-600" />

              <div>
                <h3 className="font-semibold text-green-900">
                  {t("infoTitle")}
                </h3>

                <p className="mt-1 text-sm leading-6 text-green-800">
                  {t("infoDescription")}
                </p>
              </div>
            </div>
          </section>

          <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
            <Link
              href="/buyer/dashboard"
              className="rounded-xl border border-slate-200 bg-white px-6 py-3 text-center text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              {tCommon("actions.cancel")}
            </Link>

            <button
              type="submit"
              className="rounded-xl bg-green-600 px-6 py-3 text-sm font-semibold text-white shadow-sm hover:bg-green-700"
            >
              {t("submit")}
            </button>
          </div>
        </form>
      </div>

      <style jsx>{`
        .input {
          width: 100%;
          border-radius: 0.75rem;
          border: 1px solid rgb(226 232 240);
          background: white;
          padding: 0.75rem 1rem;
          font-size: 0.875rem;
          outline: none;
        }

        .input:focus {
          border-color: rgb(34 197 94);
        }
      `}</style>
    </div>
  );
}

function Field({
  label,
  required,
  children,
}: {
  label: string;
  required?: boolean;
  children: React.ReactNode;
}) {
  return (
    <div>
      <label className="mb-2 block text-sm font-medium text-slate-700">
        {label}

        {required && <span className="ml-1 text-red-500">*</span>}
      </label>

      {children}
    </div>
  );
}