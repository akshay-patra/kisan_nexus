"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import Link from "next/link";
import {
  Building2,
  CheckCircle2,
  FileCheck2,
  Globe,
  Lock,
  Mail,
  MapPin,
  Phone,
  Save,
  Settings,
  Trash2,
  Upload,
  Users,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { tokenStore } from "@/lib/auth/tokenStore";
import { formatShortDate } from "@/lib/farmerPortalApi";
import {
  deleteBuyerLogo,
  fetchBuyerFullProfile,
  updateBuyerBusinessInfo,
  updateBuyerContactInfo,
  updateBuyerLocationInfo,
  uploadBuyerLogo,
  type BuyerFullProfileDto,
} from "@/lib/buyerStage4Api";
import {
  BuyerButton,
  BuyerErrorState,
  BuyerLoadingState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";

type ProfileTab = "overview" | "businessInfo" | "contact" | "location" | "staff";

const BUYER_TYPE_OPTIONS = [
  "WHOLESALE",
  "RETAIL",
  "PROCESSOR",
  "RESTAURANT_HOTEL",
  "TRADER",
  "GROCERY",
  "EXPORTER",
  "FPO_ORG",
  "BULK",
  "INSTITUTIONAL",
];

export default function BuyerProfile() {
  const { locale, setLocale } = useI18n();
  const tProf = useTranslations("buyer.profile");
  const tBiz = useTranslations("buyer.profile.businessInfo");
  const tContact = useTranslations("buyer.profile.contact");
  const tLoc = useTranslations("buyer.profile.location");
  const tStaff = useTranslations("buyer.profile.staff");
  const tTabs = useTranslations("buyer.profile.tabs");
  const tAct = useTranslations("buyer.profile.actions");
  const tCommon = useTranslations("common");

  const [tab, setTab] = useState<ProfileTab>("overview");
  const [profile, setProfile] = useState<BuyerFullProfileDto | null>(null);
  const [logoSrc, setLogoSrc] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  // Editable form state synced from real backend response
  const [orgName, setOrgName] = useState("");
  const [tradeName, setTradeName] = useState("");
  const [buyerType, setBuyerType] = useState("WHOLESALE");
  const [businessCategory, setBusinessCategory] = useState("");
  const [businessDescription, setBusinessDescription] = useState("");
  const [yearEstablished, setYearEstablished] = useState("");
  const [websiteUrl, setWebsiteUrl] = useState("");
  const [registrationNumber, setRegistrationNumber] = useState("");
  const [taxId, setTaxId] = useState("");
  const [preferredVarieties, setPreferredVarieties] = useState("");
  const [minOrderQty, setMinOrderQty] = useState("");
  const [maxOrderQty, setMaxOrderQty] = useState("");
  const [quantityUnit, setQuantityUnit] = useState("KG");
  const [expectedQuality, setExpectedQuality] = useState("A");
  const [purchasingFrequency, setPurchasingFrequency] = useState("");
  const [deliveryPreference, setDeliveryPreference] = useState("");
  const [profilePublic, setProfilePublic] = useState(true);

  const [primaryContactName, setPrimaryContactName] = useState("");
  const [contactDesignation, setContactDesignation] = useState("");
  const [email, setEmail] = useState("");
  const [businessPhone, setBusinessPhone] = useState("");
  const [alternateContact, setAlternateContact] = useState("");
  const [communicationPreference, setCommunicationPreference] = useState("EMAIL");
  const [preferredLanguage, setPreferredLanguage] = useState("en");

  const [registeredLocation, setRegisteredLocation] = useState("");
  const [operationalLocation, setOperationalLocation] = useState("");
  const [deliveryLocation, setDeliveryLocation] = useState("");
  const [billingAddress, setBillingAddress] = useState("");

  const syncForm = useCallback((p: BuyerFullProfileDto) => {
    setOrgName(p.organizationName ?? p.accountHolderName ?? "");
    setTradeName(p.tradeName ?? "");
    setBuyerType(p.buyerType ?? "WHOLESALE");
    setBusinessCategory(p.businessCategory ?? "");
    setBusinessDescription(p.businessDescription ?? "");
    setYearEstablished(p.yearEstablished ? String(p.yearEstablished) : "");
    setWebsiteUrl(p.websiteUrl ?? "");
    setRegistrationNumber(p.registrationNumber ?? "");
    setTaxId(p.taxId ?? "");
    setPreferredVarieties(p.preferredVarieties ?? "");
    setMinOrderQty(p.minOrderQuantity != null ? String(p.minOrderQuantity) : "");
    setMaxOrderQty(p.maxOrderQuantity != null ? String(p.maxOrderQuantity) : "");
    setQuantityUnit(p.quantityUnit ?? "KG");
    setExpectedQuality(p.expectedQuality ?? "A");
    setPurchasingFrequency(p.purchasingFrequency ?? "");
    setDeliveryPreference(p.deliveryPreference ?? "");
    setProfilePublic(p.profilePublic);

    setPrimaryContactName(p.primaryContactName ?? p.accountHolderName ?? "");
    setContactDesignation(p.contactDesignation ?? "");
    setEmail(p.email ?? "");
    setBusinessPhone(p.businessPhone ?? "");
    setAlternateContact(p.alternateContact ?? "");
    setCommunicationPreference(p.communicationPreference ?? "EMAIL");
    setPreferredLanguage(p.preferredLanguage ?? "en");

    setRegisteredLocation(p.registeredLocation ?? "");
    setOperationalLocation(p.operationalLocation ?? "");
    setDeliveryLocation(p.deliveryLocation ?? "");
    setBillingAddress(p.billingAddress ?? "");
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchBuyerFullProfile();
      setProfile(data);
      syncForm(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load buyer profile");
    } finally {
      setLoading(false);
    }
  }, [syncForm]);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const data = await fetchBuyerFullProfile();
        if (!active) return;
        setProfile(data);
        syncForm(data);
        setError(null);
      } catch (err) {
        if (!active) return;
        setError(err instanceof Error ? err.message : "Unable to load buyer profile");
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, [syncForm]);

  useEffect(() => {
    if (!profile?.hasLogo) return;
    const token = tokenStore.getAccessToken();
    if (!token) return;
    let active = true;
    let objUrl: string | null = null;
    fetch("/api/buyer/stage4/profile/logo", {
      headers: { Authorization: `Bearer ${token}` },
    })
      .then((r) => (r.ok ? r.blob() : null))
      .then((blob) => {
        if (!blob || !active) return;
        objUrl = URL.createObjectURL(blob);
        setLogoSrc(objUrl);
      })
      .catch(() => {});
    return () => {
      active = false;
      if (objUrl) URL.revokeObjectURL(objUrl);
    };
  }, [profile?.hasLogo, profile?.updatedAt]);

  async function handleLogoChange(file: File | null) {
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) {
      setError("Logo must be <= 2MB (JPG, PNG, WEBP)");
      return;
    }
    setSaving(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await uploadBuyerLogo(file);
      setProfile(updated);
      setFeedback(tAct("saved"));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Logo upload failed");
    } finally {
      setSaving(false);
    }
  }

  async function handleDeleteLogo() {
    setSaving(true);
    setError(null);
    try {
      const updated = await deleteBuyerLogo();
      setProfile(updated);
      setLogoSrc(null);
      setFeedback(tAct("saved"));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to remove logo");
    } finally {
      setSaving(false);
    }
  }

  async function saveBusiness(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await updateBuyerBusinessInfo({
        organizationName: orgName,
        tradeName: tradeName || null,
        buyerType,
        businessCategory: businessCategory || null,
        businessDescription: businessDescription || null,
        yearEstablished: yearEstablished ? Number(yearEstablished) : null,
        websiteUrl: websiteUrl || null,
        registrationNumber: registrationNumber || null,
        taxId: taxId || null,
        preferredVarieties: preferredVarieties || null,
        minOrderQuantity: minOrderQty ? Number(minOrderQty) : null,
        maxOrderQuantity: maxOrderQty ? Number(maxOrderQty) : null,
        quantityUnit: quantityUnit || null,
        expectedQuality: expectedQuality || null,
        purchasingFrequency: purchasingFrequency || null,
        deliveryPreference: deliveryPreference || null,
        profilePublic,
      });
      setProfile(updated);
      syncForm(updated);
      setFeedback(tAct("saved"));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to save business information");
    } finally {
      setSaving(false);
    }
  }

  async function saveContact(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await updateBuyerContactInfo({
        primaryContactName,
        contactDesignation: contactDesignation || null,
        email: email || null,
        businessPhone: businessPhone || null,
        alternateContact: alternateContact || null,
        communicationPreference: communicationPreference || null,
        preferredLanguage,
      });
      setProfile(updated);
      syncForm(updated);
      if (preferredLanguage === "en" || preferredLanguage === "hi" || preferredLanguage === "mr") {
        void setLocale(preferredLanguage);
      }
      setFeedback(tAct("saved"));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to save contact information");
    } finally {
      setSaving(false);
    }
  }

  async function saveLocation(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await updateBuyerLocationInfo({
        registeredLocation: registeredLocation || null,
        operationalLocation: operationalLocation || null,
        deliveryLocation: deliveryLocation || null,
        billingAddress: billingAddress || null,
      });
      setProfile(updated);
      syncForm(updated);
      setFeedback(tAct("saved"));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to save business locations");
    } finally {
      setSaving(false);
    }
  }

  if (loading && !profile) {
    return (
      <div className="mx-auto max-w-6xl p-6">
        <BuyerLoadingState rows={5} />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-6xl space-y-6 p-4 sm:p-6 lg:p-8">
      {/* Header */}
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <div className="flex flex-col gap-5 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-4">
            <div className="relative flex h-20 w-20 shrink-0 items-center justify-center overflow-hidden rounded-2xl border border-[#E5EAE5] bg-[#EAF7EF] text-[#174B35]">
              {logoSrc && profile?.hasLogo ? (
                // eslint-disable-next-line @next/next/no-img-element
                <img src={logoSrc} alt="Business Logo" className="h-full w-full object-cover" />
              ) : (
                <Building2 className="h-9 w-9" />
              )}
            </div>
            <div className="min-w-0 space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <h1 className="truncate text-xl font-bold text-[#174B35]">
                  {profile?.organizationName || profile?.accountHolderName}
                </h1>
                {profile && <BuyerStatusBadge status={profile.verificationStatus} />}
              </div>
              <p className="text-xs text-[#64748B]">
                {profile?.buyerType || "BUYER"}
                {profile?.businessCategory ? ` · ${profile.businessCategory}` : ""}
              </p>
              <div className="flex flex-wrap items-center gap-3 text-[11px] text-[#64748B]">
                <span>{tProf("buyerId", { id: `KN-BUY-${profile?.buyerId ?? ""}` })}</span>
                {profile?.memberSince && (
                  <span>
                    {tProf("memberSince", {
                      date: formatShortDate(profile.memberSince, locale),
                    })}
                  </span>
                )}
                {profile?.updatedAt && (
                  <span>
                    {tProf("lastUpdated", {
                      date: formatShortDate(profile.updatedAt, locale),
                    })}
                  </span>
                )}
              </div>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2 text-xs font-semibold text-[#174B35] hover:bg-[#EAF7EF]">
              <Upload className="h-3.5 w-3.5" />
              <span>{tAct("upload")} Logo</span>
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp"
                className="hidden"
                onChange={(e) => void handleLogoChange(e.target.files?.[0] ?? null)}
              />
            </label>
            {profile?.hasLogo && (
              <button
                type="button"
                onClick={() => void handleDeleteLogo()}
                disabled={saving}
                className="inline-flex items-center gap-1 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-100"
              >
                <Trash2 className="h-3.5 w-3.5" />
              </button>
            )}
            <BuyerButton
              variant="primary"
              size="sm"
              onClick={() => setTab("businessInfo")}
            >
              {tAct("edit")}
            </BuyerButton>
          </div>
        </div>
      </section>

      {error && <BuyerErrorState message={error} retryLabel={tCommon("actions.reload")} onRetry={() => void load()} />}
      {feedback && (
        <div className="flex items-center gap-2 rounded-2xl border border-[#168653]/30 bg-[#EAF7EF] px-4 py-3 text-sm font-semibold text-[#174B35]">
          <CheckCircle2 className="h-4.5 w-4.5 text-[#168653]" />
          <span>{feedback}</span>
        </div>
      )}

      {/* Navigation Tabs + Dedicated Sub-Portal Shortcuts */}
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E5EAE5] pb-3">
        <div className="flex flex-wrap gap-2">
          {(
            [
              ["overview", tTabs("overview")],
              ["businessInfo", tTabs("businessInfo")],
              ["contact", tTabs("contact")],
              ["location", tTabs("location")],
              ["staff", tStaff("title")],
            ] as [ProfileTab, string][]
          ).map(([id, label]) => (
            <button
              key={id}
              type="button"
              onClick={() => setTab(id)}
              className={`rounded-xl px-3.5 py-2 text-xs font-semibold transition-colors ${
                tab === id
                  ? "bg-[#174B35] text-white"
                  : "border border-[#E5EAE5] bg-white text-[#64748B] hover:text-[#174B35]"
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <div className="flex flex-wrap gap-2">
          <Link
            href="/buyer/verification"
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#168653]/30 bg-[#EAF7EF] px-3 py-1.5 text-xs font-semibold text-[#174B35]"
          >
            <FileCheck2 className="h-3.5 w-3.5" />
            {tTabs("verification")}
          </Link>
          <Link
            href="/buyer/addresses"
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#E5EAE5] bg-white px-3 py-1.5 text-xs font-semibold text-[#174B35]"
          >
            <MapPin className="h-3.5 w-3.5 text-[#168653]" />
            {tTabs("addresses")}
          </Link>
          <Link
            href="/buyer/settings"
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#E5EAE5] bg-white px-3 py-1.5 text-xs font-semibold text-[#174B35]"
          >
            <Settings className="h-3.5 w-3.5 text-[#168653]" />
            {tCommon("navigation.settings")}
          </Link>
          <Link
            href="/buyer/security"
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#E5EAE5] bg-white px-3 py-1.5 text-xs font-semibold text-[#174B35]"
          >
            <Lock className="h-3.5 w-3.5 text-[#168653]" />
            Security
          </Link>
        </div>
      </div>

      {/* Tab 1: Overview */}
      {tab === "overview" && profile && (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4 lg:col-span-7">
            <BuyerSectionHeader
              title={tProf("completionTitle")}
              subtitle={tProf("completionSubtitle")}
              badge={
                <span className="rounded-full bg-[#EAF7EF] px-2.5 py-0.5 text-xs font-bold text-[#174B35]">
                  {tProf("completionPercent", { percent: String(profile.profileCompletionPct) })}
                </span>
              }
            />
            <div className="h-2.5 overflow-hidden rounded-full bg-[#F6F8F5]">
              <div
                className="h-full rounded-full bg-[#168653] transition-all"
                style={{ width: `${profile.profileCompletionPct}%` }}
              />
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              {profile.completionBreakdown.map((sec) => (
                <div
                  key={sec.sectionKey}
                  className="flex items-center justify-between rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-3 text-xs"
                >
                  <span className="font-semibold text-[#1E2933]">{sec.label}</span>
                  <BuyerStatusBadge
                    tone={sec.completed ? "success" : "warning"}
                    label={`${sec.earnedPoints}/${sec.maxPoints}`}
                  />
                </div>
              ))}
            </div>

            {profile.missingProfileFields.length > 0 && (
              <p className="text-xs text-[#64748B]">
                {tProf("completionMissing", {
                  fields: profile.missingProfileFields.join(", "),
                })}
              </p>
            )}
          </section>

          <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-3 lg:col-span-5 text-xs">
            <BuyerSectionHeader title={tBiz("title")} />
            <div className="space-y-2 pt-1">
              <p className="flex items-center justify-between">
                <span className="text-[#64748B]">{tBiz("tradeName")}</span>
                <span className="font-semibold text-[#1E2933]">{profile.tradeName || "—"}</span>
              </p>
              <p className="flex items-center justify-between">
                <span className="text-[#64748B]">{tBiz("registrationNumber")}</span>
                <span className="font-semibold text-[#1E2933]">{profile.registrationNumber || "—"}</span>
              </p>
              <p className="flex items-center justify-between">
                <span className="text-[#64748B]">{tBiz("taxId")}</span>
                <span className="font-semibold text-[#1E2933]">{profile.taxId || "—"}</span>
              </p>
              <p className="flex items-center justify-between">
                <span className="text-[#64748B]">{tContact("primaryContactName")}</span>
                <span className="font-semibold text-[#1E2933]">{profile.primaryContactName || "—"}</span>
              </p>
              <p className="flex items-center justify-between">
                <span className="text-[#64748B]">{tLoc("registeredLocation")}</span>
                <span className="font-semibold text-[#1E2933]">{profile.registeredLocation || "—"}</span>
              </p>
              <p className="flex items-center justify-between">
                <span className="text-[#64748B]">{tLoc("deliveryLocation")}</span>
                <span className="font-semibold text-[#1E2933]">{profile.deliveryLocation || "—"}</span>
              </p>
            </div>
          </section>
        </div>
      )}

      {/* Tab 2: Business Information */}
      {tab === "businessInfo" && (
        <form onSubmit={saveBusiness} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-5">
          <BuyerSectionHeader title={tBiz("title")} subtitle={tBiz("subtitle")} />
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <Field label={tBiz("legalName")} required>
              <input
                required
                value={orgName}
                onChange={(e) => setOrgName(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("tradeName")}>
              <input
                value={tradeName}
                onChange={(e) => setTradeName(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("businessType")} required>
              <select
                value={buyerType}
                onChange={(e) => setBuyerType(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              >
                {BUYER_TYPE_OPTIONS.map((bt) => (
                  <option key={bt} value={bt}>
                    {bt.replaceAll("_", " ")}
                  </option>
                ))}
              </select>
            </Field>
            <Field label={tBiz("businessCategory")}>
              <input
                value={businessCategory}
                onChange={(e) => setBusinessCategory(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("yearEstablished")}>
              <input
                type="number"
                min={1900}
                max={2100}
                value={yearEstablished}
                onChange={(e) => setYearEstablished(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("website")} icon={<Globe className="h-3.5 w-3.5" />}>
              <input
                type="url"
                placeholder="https://"
                value={websiteUrl}
                onChange={(e) => setWebsiteUrl(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("registrationNumber")}>
              <input
                value={registrationNumber}
                onChange={(e) => setRegistrationNumber(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("taxId")}>
              <input
                value={taxId}
                onChange={(e) => setTaxId(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("minOrderQty")}>
              <input
                type="number"
                step="0.01"
                value={minOrderQty}
                onChange={(e) => setMinOrderQty(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("maxOrderQty")}>
              <input
                type="number"
                step="0.01"
                value={maxOrderQty}
                onChange={(e) => setMaxOrderQty(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tBiz("quantityUnit")}>
              <select
                value={quantityUnit}
                onChange={(e) => setQuantityUnit(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              >
                <option value="KG">{tBiz("quantityUnitOptions.kg")}</option>
                <option value="QUINTAL">{tBiz("quantityUnitOptions.quintal")}</option>
                <option value="TON">{tBiz("quantityUnitOptions.ton")}</option>
              </select>
            </Field>
            <Field label={tBiz("expectedQuality")}>
              <select
                value={expectedQuality}
                onChange={(e) => setExpectedQuality(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              >
                <option value="A">{tBiz("qualityOptions.gradeA")}</option>
                <option value="B">{tBiz("qualityOptions.gradeB")}</option>
                <option value="C">{tBiz("qualityOptions.gradeC")}</option>
              </select>
            </Field>
          </div>
          <Field label={tBiz("description")}>
            <textarea
              rows={3}
              value={businessDescription}
              onChange={(e) => setBusinessDescription(e.target.value)}
              className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
            />
          </Field>
          <label className="flex items-center gap-2 text-xs font-medium text-[#1E2933]">
            <input
              type="checkbox"
              checked={profilePublic}
              onChange={(e) => setProfilePublic(e.target.checked)}
              className="h-4 w-4 rounded accent-[#168653]"
            />
            {tBiz("profilePublic")}
          </label>
          <div className="flex justify-end">
            <BuyerButton type="submit" variant="primary" disabled={saving}>
              <Save className="h-4 w-4" />
              {saving ? tAct("saving") : tAct("save")}
            </BuyerButton>
          </div>
        </form>
      )}

      {/* Tab 3: Contact Information */}
      {tab === "contact" && (
        <form onSubmit={saveContact} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-5">
          <BuyerSectionHeader title={tContact("title")} subtitle={tContact("subtitle")} />
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <Field label={tContact("primaryContactName")} required>
              <input
                required
                value={primaryContactName}
                onChange={(e) => setPrimaryContactName(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tContact("contactDesignation")}>
              <input
                value={contactDesignation}
                onChange={(e) => setContactDesignation(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tContact("email")} icon={<Mail className="h-3.5 w-3.5" />}>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tContact("businessPhone")} icon={<Phone className="h-3.5 w-3.5" />}>
              <input
                value={businessPhone}
                onChange={(e) => setBusinessPhone(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tContact("alternateContact")}>
              <input
                value={alternateContact}
                onChange={(e) => setAlternateContact(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tContact("communicationPreference")}>
              <select
                value={communicationPreference}
                onChange={(e) => setCommunicationPreference(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              >
                <option value="EMAIL">{tContact("communicationOptions.email")}</option>
                <option value="PHONE">{tContact("communicationOptions.phone")}</option>
                <option value="WHATSAPP">{tContact("communicationOptions.whatsapp")}</option>
                <option value="BOTH">{tContact("communicationOptions.both")}</option>
              </select>
            </Field>
            <Field label={tContact("preferredLanguage")}>
              <select
                value={preferredLanguage}
                onChange={(e) => setPreferredLanguage(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              >
                <option value="en">English</option>
                <option value="hi">हिन्दी</option>
                <option value="mr">मराठी</option>
              </select>
            </Field>
          </div>
          <div className="flex justify-end">
            <BuyerButton type="submit" variant="primary" disabled={saving}>
              <Save className="h-4 w-4" />
              {saving ? tAct("saving") : tAct("save")}
            </BuyerButton>
          </div>
        </form>
      )}

      {/* Tab 4: Location */}
      {tab === "location" && (
        <form onSubmit={saveLocation} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-5">
          <BuyerSectionHeader title={tLoc("title")} subtitle={tLoc("subtitle")} />
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <Field label={tLoc("registeredLocation")}>
              <input
                value={registeredLocation}
                onChange={(e) => setRegisteredLocation(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tLoc("operationalLocation")}>
              <input
                value={operationalLocation}
                onChange={(e) => setOperationalLocation(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tLoc("deliveryLocation")}>
              <input
                value={deliveryLocation}
                onChange={(e) => setDeliveryLocation(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
            <Field label={tLoc("billingAddress")}>
              <input
                value={billingAddress}
                onChange={(e) => setBillingAddress(e.target.value)}
                className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-sm focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </Field>
          </div>
          <p className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-xs text-[#64748B]">
            {tLoc("mapNote")}
          </p>
          <div className="flex justify-end">
            <BuyerButton type="submit" variant="primary" disabled={saving}>
              <Save className="h-4 w-4" />
              {saving ? tAct("saving") : tAct("save")}
            </BuyerButton>
          </div>
        </form>
      )}

      {/* Tab 5: Staff & Permissions (Honest Future Dependency) */}
      {tab === "staff" && profile && (
        <section className="rounded-2xl border border-[#E5EAE5] bg-white p-6 space-y-3">
          <div className="flex items-start gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#174B35]">
              <Users className="h-5 w-5" />
            </div>
            <div className="space-y-1">
              <h2 className="text-base font-bold text-[#174B35]">{tStaff("title")}</h2>
              <p className="text-sm text-[#64748B]">{profile.multiUserStaffNote}</p>
              <p className="text-xs font-medium text-[#1E2933] pt-1">{tStaff("notSupported")}</p>
              <p className="text-xs text-[#64748B]">{tStaff("futureDependency")}</p>
            </div>
          </div>
        </section>
      )}
    </div>
  );
}

function Field({
  label,
  required,
  icon,
  children,
}: {
  label: string;
  required?: boolean;
  icon?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <label className="block space-y-1.5">
      <span className="flex items-center gap-1.5 text-xs font-semibold text-[#1E2933]">
        {icon}
        {label}
        {required && <span className="text-rose-600">*</span>}
      </span>
      {children}
    </label>
  );
}
