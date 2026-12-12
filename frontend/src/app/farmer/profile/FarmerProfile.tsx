"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import {
  Camera,
  CheckCircle2,
  Mail,
  MapPin,
  Phone,
  ShieldCheck,
  Trash2,
  UserCheck,
  UserCircle,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { SUPPORTED_LOCALES, type Locale } from "@/i18n/config";
import {
  FarmerButton,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerSelect,
  FarmerStatusBadge,
  FarmerTabs,
} from "@/components/farmer/FarmerUi";
import { formatShortDate, statusBadgeTone } from "@/lib/farmerPortalApi";
import {
  deleteFarmerPhoto,
  fetchFarmerPhotoBlobUrl,
  fetchFarmerProfile,
  Stage4ApiError,
  updateFarmerProfile,
  uploadFarmerPhoto,
  type FarmerProfileData,
} from "@/lib/farmerStage4Api";

type ProfileTab = "overview" | "personal" | "contact" | "account";

interface ProfileFormState {
  fullName: string;
  email: string;
  preferredLanguage: string;
  dateOfBirth: string;
  gender: string;
  farmingType: string;
  farmLocation: string;
  farmSize: string;
  farmSizeUnit: string;
  village: string;
  taluka: string;
  district: string;
  state: string;
  pinCode: string;
  residentialAddress: string;
  communicationAddress: string;
  contactPreference: string;
}

function toFormState(data: FarmerProfileData): ProfileFormState {
  return {
    fullName: data.fullName ?? "",
    email: data.email ?? "",
    preferredLanguage: data.preferredLanguage ?? "en",
    dateOfBirth: data.dateOfBirth ?? "",
    gender: data.gender ?? "",
    farmingType: data.farmingType ?? "",
    farmLocation: data.farmLocation ?? "",
    farmSize: data.farmSize !== null && data.farmSize !== undefined ? String(data.farmSize) : "",
    farmSizeUnit: data.farmSizeUnit ?? "ACRE",
    village: data.village ?? "",
    taluka: data.taluka ?? "",
    district: data.district ?? "",
    state: data.state ?? "",
    pinCode: data.pinCode ?? "",
    residentialAddress: data.residentialAddress ?? "",
    communicationAddress: data.communicationAddress ?? "",
    contactPreference: data.contactPreference ?? "MOBILE",
  };
}

export default function FarmerProfile() {
  const { locale, setLocale } = useI18n();
  const t = useTranslations("farmer.stage4.profile");
  const tCommon = useTranslations("farmer.stage4.common");
  const tNav = useTranslations("farmer.portal");
  const tStage3 = useTranslations("farmer.stage3");

  const [tab, setTab] = useState<ProfileTab>("overview");
  const [profile, setProfile] = useState<FarmerProfileData | null>(null);
  const [form, setForm] = useState<ProfileFormState | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [photoBusy, setPhotoBusy] = useState(false);
  const [photoUrl, setPhotoUrl] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(null);
  const photoInputRef = useRef<HTMLInputElement | null>(null);
  const activePhotoUrlRef = useRef<string | null>(null);

  const revokePhotoUrl = useCallback(() => {
    if (activePhotoUrlRef.current) {
      URL.revokeObjectURL(activePhotoUrlRef.current);
      activePhotoUrlRef.current = null;
    }
    setPhotoUrl(null);
  }, []);

  const loadPhotoIfPresent = useCallback(
    async (hasPhoto: boolean) => {
      revokePhotoUrl();
      if (!hasPhoto) return;
      try {
        const url = await fetchFarmerPhotoBlobUrl();
        activePhotoUrlRef.current = url;
        setPhotoUrl(url);
      } catch {
        // Photo load failure should not block profile editing.
      }
    },
    [revokePhotoUrl]
  );

  const loadProfile = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchFarmerProfile();
      setProfile(data);
      setForm(toFormState(data));
      await loadPhotoIfPresent(data.hasProfilePhoto);
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("loading"));
    } finally {
      setLoading(false);
    }
  }, [loadPhotoIfPresent, tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadProfile();
    });
    return () => {
      cancelled = true;
      revokePhotoUrl();
    };
  }, [loadProfile, revokePhotoUrl]);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!form || saving) return;

    if (form.fullName.trim().length < 2) {
      setFeedback({ tone: "error", message: `${t("fields.fullName")} (>= 2)` });
      return;
    }
    if (form.pinCode.trim() && !/^[1-9][0-9]{5}$/.test(form.pinCode.trim())) {
      setFeedback({ tone: "error", message: `${t("fields.pinCode")}: 6 digits` });
      return;
    }
    if (form.farmSize.trim() && (Number.isNaN(Number(form.farmSize)) || Number(form.farmSize) <= 0)) {
      setFeedback({ tone: "error", message: `${t("fields.farmSize")} > 0` });
      return;
    }

    setSaving(true);
    setFeedback(null);
    try {
      const updated = await updateFarmerProfile({
        fullName: form.fullName.trim(),
        email: form.email.trim() || undefined,
        preferredLanguage: form.preferredLanguage,
        dateOfBirth: form.dateOfBirth || null,
        gender: form.gender || undefined,
        farmingType: (form.farmingType || undefined) as
          | "CONVENTIONAL"
          | "ORGANIC"
          | "NATURAL"
          | "MIXED"
          | undefined,
        farmLocation: form.farmLocation.trim() || undefined,
        farmSize: form.farmSize.trim() ? Number(form.farmSize) : undefined,
        farmSizeUnit: form.farmSizeUnit || undefined,
        village: form.village.trim(),
        taluka: form.taluka.trim(),
        district: form.district.trim(),
        state: form.state.trim(),
        pinCode: form.pinCode.trim(),
        residentialAddress: form.residentialAddress.trim(),
        communicationAddress: form.communicationAddress.trim(),
        contactPreference: form.contactPreference || undefined,
      });
      setProfile(updated);
      setForm(toFormState(updated));
      if (
        updated.preferredLanguage !== locale &&
        SUPPORTED_LOCALES.includes(updated.preferredLanguage as Locale)
      ) {
        await setLocale(updated.preferredLanguage as Locale);
      }
      setFeedback({ tone: "success", message: t("savedSuccess") });
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const handlePhotoUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    setPhotoBusy(true);
    setFeedback(null);
    try {
      const updated = await uploadFarmerPhoto(file);
      setProfile(updated);
      await loadPhotoIfPresent(updated.hasProfilePhoto);
      setFeedback({ tone: "success", message: t("photoUpdated") });
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Error ? err.message : tCommon("retry"),
      });
    } finally {
      setPhotoBusy(false);
    }
  };

  const handleRemovePhoto = async () => {
    setPhotoBusy(true);
    setFeedback(null);
    try {
      const updated = await deleteFarmerPhoto();
      setProfile(updated);
      revokePhotoUrl();
      setFeedback({ tone: "success", message: t("photoRemoved") });
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Error ? err.message : tCommon("retry"),
      });
    } finally {
      setPhotoBusy(false);
    }
  };

  if (loading) {
    return (
      <div className="mx-auto w-full max-w-6xl px-4 py-6 sm:px-6 lg:px-8">
        <FarmerLoadingState rows={4} />
      </div>
    );
  }

  if (error || !profile || !form) {
    return (
      <div className="mx-auto w-full max-w-6xl px-4 py-6 sm:px-6 lg:px-8">
        <FarmerErrorState
          title={t("title")}
          subtitle={error ?? tCommon("loading")}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadProfile()}
        />
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-6xl space-y-6 px-4 py-6 sm:px-6 lg:px-8">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: tNav("items.farmerProfile") },
        ]}
        badge={
          <FarmerStatusBadge tone={statusBadgeTone(profile.verificationStatus)}>
            <ShieldCheck className="h-3.5 w-3.5" />
            {tStage3(`verificationValues.${profile.verificationStatus}`)}
          </FarmerStatusBadge>
        }
      />

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      <FarmerTabs
        activeKey={tab}
        onChange={(k) => setTab(k as ProfileTab)}
        tabs={[
          { key: "overview", label: t("tabs.overview") },
          { key: "personal", label: t("tabs.personal") },
          { key: "contact", label: t("tabs.contact") },
          { key: "account", label: t("tabs.account") },
        ]}
      />

      {tab === "overview" && (
        <div className="grid gap-6 lg:grid-cols-12">
          <div className="space-y-6 lg:col-span-7">
            <FarmerInfoCard>
              <div className="flex flex-col gap-5 sm:flex-row sm:items-center">
                <div className="relative flex h-20 w-20 shrink-0 items-center justify-center overflow-hidden rounded-2xl border border-[#168653]/25 bg-[#EAF7EF] text-[#174B35]">
                  {photoUrl ? (
                    // eslint-disable-next-line @next/next/no-img-element
                    <img
                      src={photoUrl}
                      alt={profile.fullName}
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <UserCircle className="h-10 w-10" />
                  )}
                </div>
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-xl font-bold text-[#1E2933]">{profile.fullName}</h2>
                    <FarmerStatusBadge tone="neutral">
                      #{profile.farmerId}
                    </FarmerStatusBadge>
                  </div>
                  <div className="mt-2 flex flex-wrap gap-x-4 gap-y-1.5 text-xs text-[#64748B]">
                    <span className="inline-flex items-center gap-1.5">
                      <Phone className="h-3.5 w-3.5 text-[#168653]" />
                      {profile.mobileNumber}
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <Mail className="h-3.5 w-3.5 text-[#168653]" />
                      {profile.email ?? tCommon("notProvided")}
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <MapPin className="h-3.5 w-3.5 text-[#168653]" />
                      {[profile.village, profile.district, profile.state].filter(Boolean).join(", ") ||
                        profile.farmLocation ||
                        tCommon("notProvided")}
                    </span>
                  </div>
                </div>
              </div>

              <div className="mt-6 grid grid-cols-2 gap-3 border-t border-[#E5EAE5] pt-5 sm:grid-cols-3">
                <div>
                  <p className="text-xs text-[#64748B]">{t("fields.village")}</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">
                    {profile.village ?? tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("fields.district")}</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">
                    {profile.district ?? tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("fields.state")}</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">
                    {profile.state ?? tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("fields.farmingType")}</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">
                    {profile.farmingType
                      ? t(`farmingTypes.${profile.farmingType}`)
                      : tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("fields.memberSince")}</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">
                    {formatShortDate(profile.memberSince, locale)}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("fields.verificationStatus")}</p>
                  <p className="mt-1 text-sm font-semibold text-[#174B35]">
                    {tStage3(`verificationValues.${profile.verificationStatus}`)}
                  </p>
                </div>
              </div>

              <div className="mt-5 flex flex-wrap gap-2.5 border-t border-[#E5EAE5] pt-4">
                <FarmerButton size="sm" onClick={() => setTab("personal")}>
                  {t("tabs.personal")}
                </FarmerButton>
                <FarmerButton size="sm" variant="secondary" onClick={() => setTab("contact")}>
                  {t("tabs.contact")}
                </FarmerButton>
                <FarmerButton size="sm" variant="secondary" href="/farmer/farms">
                  {tNav("items.farmDetails")}
                </FarmerButton>
                <FarmerButton size="sm" variant="secondary" href="/farmer/documents">
                  {tNav("items.documents")}
                </FarmerButton>
              </div>
            </FarmerInfoCard>
          </div>

          <div className="lg:col-span-5">
            <FarmerInfoCard
              title={`${t("completionHeading")} (${profile.profileCompletionPct}%)`}
              subtitle={t("completionSubtitle")}
            >
              <div className="mb-4 h-2.5 w-full overflow-hidden rounded-full bg-[#EAF7EF]">
                <div
                  className="h-full rounded-full bg-[#168653] transition-all duration-500"
                  style={{ width: `${Math.min(100, Math.max(0, profile.profileCompletionPct))}%` }}
                />
              </div>

              <div className="space-y-3">
                {profile.completionBreakdown.map((sec) => {
                  const targetHref =
                    sec.sectionKey === "farms"
                      ? "/farmer/farms"
                      : sec.sectionKey === "crops"
                      ? "/farmer/crops"
                      : sec.sectionKey === "documents"
                      ? "/farmer/documents"
                      : undefined;
                  return (
                    <div
                      key={sec.sectionKey}
                      className="flex items-center justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5"
                    >
                      <div className="min-w-0">
                        <p className="text-xs font-semibold text-[#1E2933]">
                          {t(`sections.${sec.sectionKey}`)}
                        </p>
                        <p className="mt-0.5 text-[11px] text-[#64748B]">
                          {sec.completedFields}/{sec.totalFields} · {sec.completionPct}%
                        </p>
                      </div>
                      {sec.complete ? (
                        <FarmerStatusBadge tone="success">
                          <CheckCircle2 className="h-3.5 w-3.5" />
                          100%
                        </FarmerStatusBadge>
                      ) : targetHref ? (
                        <FarmerButton size="sm" variant="ghost" href={targetHref}>
                          {tCommon("edit")}
                        </FarmerButton>
                      ) : (
                        <FarmerButton
                          size="sm"
                          variant="ghost"
                          onClick={() =>
                            setTab(sec.sectionKey === "contact" ? "contact" : "personal")
                          }
                        >
                          {tCommon("edit")}
                        </FarmerButton>
                      )}
                    </div>
                  );
                })}
              </div>
            </FarmerInfoCard>
          </div>
        </div>
      )}

      {tab === "personal" && (
        <FarmerInfoCard title={t("tabs.personal")}>
          <div className="mb-6 flex flex-col justify-between gap-4 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4 sm:flex-row sm:items-center">
            <div className="flex items-center gap-4">
              <div className="flex h-16 w-16 shrink-0 items-center justify-center overflow-hidden rounded-2xl border border-[#168653]/25 bg-white text-[#174B35]">
                {photoUrl ? (
                  // eslint-disable-next-line @next/next/no-img-element
                  <img src={photoUrl} alt={profile.fullName} className="h-full w-full object-cover" />
                ) : (
                  <UserCircle className="h-8 w-8" />
                )}
              </div>
              <div>
                <p className="text-sm font-semibold text-[#1E2933]">{t("photoTitle")}</p>
                <p className="mt-0.5 text-xs text-[#64748B]">{t("photoHint")}</p>
              </div>
            </div>
            <div className="flex flex-wrap gap-2">
              <input
                ref={photoInputRef}
                type="file"
                accept="image/jpeg,image/png,image/webp"
                onChange={handlePhotoUpload}
                className="hidden"
              />
              <FarmerButton
                size="sm"
                variant="secondary"
                disabled={photoBusy}
                onClick={() => photoInputRef.current?.click()}
              >
                <Camera className="h-4 w-4" />
                {t("uploadPhoto")}
              </FarmerButton>
              {profile.hasProfilePhoto && (
                <FarmerButton
                  size="sm"
                  variant="ghost"
                  disabled={photoBusy}
                  onClick={() => void handleRemovePhoto()}
                >
                  <Trash2 className="h-4 w-4" />
                  {t("removePhoto")}
                </FarmerButton>
              )}
            </div>
          </div>

          <form onSubmit={handleSave} className="space-y-5">
            <div className="grid gap-4 md:grid-cols-2">
              <FarmerInput
                label={t("fields.fullName")}
                value={form.fullName}
                onChange={(e) => setForm({ ...form, fullName: e.target.value })}
                required
              />
              <FarmerInput
                label={t("fields.mobileNumber")}
                value={profile.mobileNumber}
                disabled
              />
              <FarmerInput
                label={t("fields.email")}
                type="email"
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
              />
              <FarmerSelect
                label={t("fields.preferredLanguage")}
                value={form.preferredLanguage}
                onChange={(e) => setForm({ ...form, preferredLanguage: e.target.value })}
              >
                <option value="en">English (en)</option>
                <option value="hi">हिन्दी (hi)</option>
                <option value="mr">मराठी (mr)</option>
              </FarmerSelect>
              <FarmerInput
                label={t("fields.dateOfBirth")}
                type="date"
                value={form.dateOfBirth}
                onChange={(e) => setForm({ ...form, dateOfBirth: e.target.value })}
              />
              <FarmerSelect
                label={t("fields.gender")}
                value={form.gender}
                onChange={(e) => setForm({ ...form, gender: e.target.value })}
              >
                <option value="">{tCommon("notProvided")}</option>
                <option value="MALE">{t("genders.MALE")}</option>
                <option value="FEMALE">{t("genders.FEMALE")}</option>
                <option value="OTHER">{t("genders.OTHER")}</option>
                <option value="PREFER_NOT_TO_SAY">{t("genders.PREFER_NOT_TO_SAY")}</option>
              </FarmerSelect>
              <FarmerSelect
                label={t("fields.farmingType")}
                value={form.farmingType}
                onChange={(e) => setForm({ ...form, farmingType: e.target.value })}
              >
                <option value="">{tCommon("notProvided")}</option>
                <option value="CONVENTIONAL">{t("farmingTypes.CONVENTIONAL")}</option>
                <option value="ORGANIC">{t("farmingTypes.ORGANIC")}</option>
                <option value="NATURAL">{t("farmingTypes.NATURAL")}</option>
                <option value="MIXED">{t("farmingTypes.MIXED")}</option>
              </FarmerSelect>
              <div className="grid grid-cols-2 gap-3">
                <FarmerInput
                  label={t("fields.farmSize")}
                  type="number"
                  step="0.01"
                  min="0.01"
                  value={form.farmSize}
                  onChange={(e) => setForm({ ...form, farmSize: e.target.value })}
                />
                <FarmerSelect
                  label={t("fields.farmSizeUnit")}
                  value={form.farmSizeUnit}
                  onChange={(e) => setForm({ ...form, farmSizeUnit: e.target.value })}
                >
                  <option value="ACRE">ACRE</option>
                  <option value="HECTARE">HECTARE</option>
                  <option value="GUNTHA">GUNTHA</option>
                </FarmerSelect>
              </div>
            </div>

            <div className="flex flex-wrap justify-end gap-2.5 border-t border-[#E5EAE5] pt-4">
              <FarmerButton
                variant="secondary"
                onClick={() => {
                  setForm(toFormState(profile));
                  setFeedback(null);
                }}
              >
                {tCommon("cancel")}
              </FarmerButton>
              <FarmerButton type="submit" disabled={saving}>
                {saving ? tCommon("saving") : tCommon("saveChanges")}
              </FarmerButton>
            </div>
          </form>
        </FarmerInfoCard>
      )}

      {tab === "contact" && (
        <FarmerInfoCard title={t("tabs.contact")}>
          <form onSubmit={handleSave} className="space-y-5">
            <div className="grid gap-4 md:grid-cols-2">
              <FarmerInput
                label={t("fields.village")}
                value={form.village}
                onChange={(e) => setForm({ ...form, village: e.target.value })}
              />
              <FarmerInput
                label={t("fields.taluka")}
                value={form.taluka}
                onChange={(e) => setForm({ ...form, taluka: e.target.value })}
              />
              <FarmerInput
                label={t("fields.district")}
                value={form.district}
                onChange={(e) => setForm({ ...form, district: e.target.value })}
              />
              <FarmerInput
                label={t("fields.state")}
                value={form.state}
                onChange={(e) => setForm({ ...form, state: e.target.value })}
              />
              <FarmerInput
                label={t("fields.pinCode")}
                maxLength={6}
                value={form.pinCode}
                onChange={(e) => setForm({ ...form, pinCode: e.target.value.replace(/\D/g, "") })}
              />
              <FarmerSelect
                label={t("fields.contactPreference")}
                value={form.contactPreference}
                onChange={(e) => setForm({ ...form, contactPreference: e.target.value })}
              >
                <option value="MOBILE">{t("contactPrefs.MOBILE")}</option>
                <option value="WHATSAPP">{t("contactPrefs.WHATSAPP")}</option>
                <option value="EMAIL">{t("contactPrefs.EMAIL")}</option>
                <option value="ANY">{t("contactPrefs.ANY")}</option>
              </FarmerSelect>
            </div>

            <div className="grid gap-4 md:grid-cols-2">
              <FarmerInput
                label={t("fields.residentialAddress")}
                value={form.residentialAddress}
                onChange={(e) => setForm({ ...form, residentialAddress: e.target.value })}
              />
              <div>
                <FarmerInput
                  label={t("fields.communicationAddress")}
                  value={form.communicationAddress}
                  onChange={(e) => setForm({ ...form, communicationAddress: e.target.value })}
                />
                <button
                  type="button"
                  onClick={() =>
                    setForm({ ...form, communicationAddress: form.residentialAddress })
                  }
                  className="mt-1.5 text-xs font-semibold text-[#168653] hover:underline"
                >
                  {t("copyResidential")}
                </button>
              </div>
            </div>

            <FarmerInput
              label={t("fields.farmLocation")}
              value={form.farmLocation}
              onChange={(e) => setForm({ ...form, farmLocation: e.target.value })}
            />

            <div className="flex flex-wrap justify-end gap-2.5 border-t border-[#E5EAE5] pt-4">
              <FarmerButton
                variant="secondary"
                onClick={() => {
                  setForm(toFormState(profile));
                  setFeedback(null);
                }}
              >
                {tCommon("cancel")}
              </FarmerButton>
              <FarmerButton type="submit" disabled={saving}>
                {saving ? tCommon("saving") : tCommon("saveChanges")}
              </FarmerButton>
            </div>
          </form>
        </FarmerInfoCard>
      )}

      {tab === "account" && (
        <FarmerInfoCard title={t("tabs.account")}>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4">
              <p className="text-xs text-[#64748B]">{t("fields.farmerId")}</p>
              <p className="mt-1 font-bold text-[#1E2933]">FN-{profile.farmerId}</p>
            </div>
            <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4">
              <p className="text-xs text-[#64748B]">{t("fields.accountStatus")}</p>
              <p className="mt-1 font-bold text-[#174B35]">{profile.accountStatus}</p>
            </div>
            <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4">
              <p className="text-xs text-[#64748B]">{t("fields.roleStatus")}</p>
              <p className="mt-1 font-bold text-[#174B35]">{profile.roleStatus}</p>
            </div>
            <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4">
              <p className="text-xs text-[#64748B]">{t("fields.verificationStatus")}</p>
              <p className="mt-1 font-bold text-[#1E2933]">
                {tStage3(`verificationValues.${profile.verificationStatus}`)}
              </p>
            </div>
            <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4">
              <p className="text-xs text-[#64748B]">{t("fields.memberSince")}</p>
              <p className="mt-1 font-semibold text-[#1E2933]">
                {formatShortDate(profile.memberSince, locale)}
              </p>
            </div>
            <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4">
              <p className="text-xs text-[#64748B]">{t("fields.lastUpdated")}</p>
              <p className="mt-1 font-semibold text-[#1E2933]">
                {formatShortDate(profile.updatedAt, locale)}
              </p>
            </div>
          </div>

          <div className="mt-5 flex flex-col justify-between gap-3 rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 p-4 sm:flex-row sm:items-center">
            <div className="flex items-start gap-2.5 text-xs text-[#174B35]">
              <UserCheck className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{t("accountSecurityNote")}</span>
            </div>
            <FarmerButton size="sm" variant="secondary" href="/farmer/security">
              {t("goToSecurity")}
            </FarmerButton>
          </div>
        </FarmerInfoCard>
      )}
    </div>
  );
}
