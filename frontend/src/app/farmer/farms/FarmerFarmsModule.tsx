"use client";

import { useCallback, useEffect, useState } from "react";
import {
  Compass,
  Droplets,
  Info,
  Layers,
  MapPin,
  Navigation,
  Pencil,
  Plus,
  ShieldCheck,
  Sprout,
  Tractor,
  Trash2,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerConfirmDialog,
  FarmerDataTable,
  FarmerEmptyState,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
  FarmerKpiCard,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerSelect,
  FarmerStatusBadge,
  FarmerTabs,
  type TableColumn,
} from "@/components/farmer/FarmerUi";
import { formatNumber } from "@/components/farmer/Stage3Helpers";
import { formatShortDate } from "@/lib/farmerPortalApi";
import {
  createFarmerFarm,
  deleteFarmerFarm,
  fetchFarmerFarms,
  Stage4ApiError,
  updateFarmerFarm,
  updateFarmerFarmLocation,
  type FarmerFarmItem,
  type FarmListResponse,
} from "@/lib/farmerStage4Api";

type FarmTab =
  | "overview"
  | "register"
  | "land"
  | "location"
  | "infrastructure"
  | "ownership";

interface FarmFormState {
  farmName: string;
  totalArea: string;
  cultivatedArea: string;
  availableArea: string;
  areaUnit: string;
  ownershipType: "OWNED" | "LEASED" | "SHARED_CULTIVATION" | "OTHER";
  surveyNumber: string;
  leaseDetails: string;
  village: string;
  taluka: string;
  district: string;
  state: string;
  pinCode: string;
  farmAddress: string;
  latitude: string;
  longitude: string;
  locationAccuracyMeters: string;
  irrigationAvailable: boolean;
  waterSource: string;
  irrigationType: string;
  storageFacilities: string;
  farmEquipment: string;
  protectedCultivation: boolean;
  infrastructureNotes: string;
  registrationStatus: "ACTIVE" | "INACTIVE";
}

function emptyFarmForm(): FarmFormState {
  return {
    farmName: "",
    totalArea: "",
    cultivatedArea: "",
    availableArea: "",
    areaUnit: "ACRE",
    ownershipType: "OWNED",
    surveyNumber: "",
    leaseDetails: "",
    village: "",
    taluka: "",
    district: "",
    state: "",
    pinCode: "",
    farmAddress: "",
    latitude: "",
    longitude: "",
    locationAccuracyMeters: "",
    irrigationAvailable: false,
    waterSource: "",
    irrigationType: "",
    storageFacilities: "",
    farmEquipment: "",
    protectedCultivation: false,
    infrastructureNotes: "",
    registrationStatus: "ACTIVE",
  };
}

function farmToForm(f: FarmerFarmItem): FarmFormState {
  return {
    farmName: f.farmName,
    totalArea: String(f.totalArea),
    cultivatedArea: f.cultivatedArea !== null ? String(f.cultivatedArea) : "",
    availableArea: f.availableArea !== null ? String(f.availableArea) : "",
    areaUnit: f.areaUnit,
    ownershipType: f.ownershipType,
    surveyNumber: f.surveyNumber ?? "",
    leaseDetails: f.leaseDetails ?? "",
    village: f.village ?? "",
    taluka: f.taluka ?? "",
    district: f.district ?? "",
    state: f.state ?? "",
    pinCode: f.pinCode ?? "",
    farmAddress: f.farmAddress ?? "",
    latitude: f.latitude !== null ? String(f.latitude) : "",
    longitude: f.longitude !== null ? String(f.longitude) : "",
    locationAccuracyMeters:
      f.locationAccuracyMeters !== null ? String(f.locationAccuracyMeters) : "",
    irrigationAvailable: f.irrigationAvailable,
    waterSource: f.waterSource ?? "",
    irrigationType: f.irrigationType ?? "",
    storageFacilities: f.storageFacilities ?? "",
    farmEquipment: f.farmEquipment ?? "",
    protectedCultivation: f.protectedCultivation,
    infrastructureNotes: f.infrastructureNotes ?? "",
    registrationStatus: f.registrationStatus,
  };
}

export default function FarmerFarmsModule() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage4.farms");
  const tCommon = useTranslations("farmer.stage4.common");
  const tNav = useTranslations("farmer.portal");

  const [tab, setTab] = useState<FarmTab>("overview");
  const [data, setData] = useState<FarmListResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form, setForm] = useState<FarmFormState>(emptyFarmForm);
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<FarmerFarmItem | null>(null);
  const [selectedLocFarmId, setSelectedLocFarmId] = useState<number | null>(null);
  const [locForm, setLocForm] = useState({
    farmAddress: "",
    village: "",
    taluka: "",
    district: "",
    state: "",
    pinCode: "",
    latitude: "",
    longitude: "",
    locationAccuracyMeters: "",
  });
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(null);

  const syncLocationEditor = useCallback((farm: FarmerFarmItem | undefined) => {
    if (!farm) return;
    setSelectedLocFarmId(farm.id);
    setLocForm({
      farmAddress: farm.farmAddress ?? "",
      village: farm.village ?? "",
      taluka: farm.taluka ?? "",
      district: farm.district ?? "",
      state: farm.state ?? "",
      pinCode: farm.pinCode ?? "",
      latitude: farm.latitude !== null ? String(farm.latitude) : "",
      longitude: farm.longitude !== null ? String(farm.longitude) : "",
      locationAccuracyMeters:
        farm.locationAccuracyMeters !== null ? String(farm.locationAccuracyMeters) : "",
    });
  }, []);

  const loadFarms = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await fetchFarmerFarms();
      setData(res);
      if (res.farms.length > 0) {
        const current = res.farms.find((f) => f.id === selectedLocFarmId) ?? res.farms[0];
        syncLocationEditor(current);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("loading"));
    } finally {
      setLoading(false);
    }
  }, [selectedLocFarmId, syncLocationEditor, tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadFarms();
    });
    return () => {
      cancelled = true;
    };
  }, [loadFarms]);

  const startCreate = () => {
    setEditingId(null);
    setForm(emptyFarmForm());
    setTab("register");
    setFeedback(null);
  };

  const startEdit = (farm: FarmerFarmItem) => {
    setEditingId(farm.id);
    setForm(farmToForm(farm));
    setTab("register");
    setFeedback(null);
  };

  const handleSaveFarm = async (e: React.FormEvent) => {
    e.preventDefault();
    if (saving) return;

    const total = Number(form.totalArea);
    if (!form.farmName.trim()) {
      setFeedback({ tone: "error", message: `${t("fields.farmName")} required` });
      return;
    }
    if (!form.totalArea || Number.isNaN(total) || total <= 0) {
      setFeedback({ tone: "error", message: `${t("fields.totalArea")} > 0` });
      return;
    }
    const cultivated = form.cultivatedArea.trim() ? Number(form.cultivatedArea) : null;
    if (cultivated !== null && cultivated > total) {
      setFeedback({
        tone: "error",
        message: `${t("fields.cultivatedArea")} <= ${t("fields.totalArea")}`,
      });
      return;
    }

    setSaving(true);
    setFeedback(null);
    try {
      const payload = {
        farmName: form.farmName.trim(),
        farmAddress: form.farmAddress.trim() || undefined,
        village: form.village.trim() || undefined,
        taluka: form.taluka.trim() || undefined,
        district: form.district.trim() || undefined,
        state: form.state.trim() || undefined,
        pinCode: form.pinCode.trim() || undefined,
        totalArea: total,
        cultivatedArea: cultivated,
        availableArea: form.availableArea.trim() ? Number(form.availableArea) : null,
        areaUnit: form.areaUnit,
        ownershipType: form.ownershipType,
        surveyNumber: form.surveyNumber.trim() || undefined,
        leaseDetails: form.leaseDetails.trim() || undefined,
        latitude: form.latitude.trim() ? Number(form.latitude) : null,
        longitude: form.longitude.trim() ? Number(form.longitude) : null,
        locationAccuracyMeters: form.locationAccuracyMeters.trim()
          ? Number(form.locationAccuracyMeters)
          : null,
        irrigationAvailable: form.irrigationAvailable,
        waterSource: form.waterSource || undefined,
        irrigationType: form.irrigationType || undefined,
        storageFacilities: form.storageFacilities.trim() || undefined,
        farmEquipment: form.farmEquipment.trim() || undefined,
        protectedCultivation: form.protectedCultivation,
        infrastructureNotes: form.infrastructureNotes.trim() || undefined,
        registrationStatus: form.registrationStatus,
      };
      if (editingId) {
        await updateFarmerFarm(editingId, payload);
      } else {
        await createFarmerFarm(payload);
      }
      setEditingId(null);
      setForm(emptyFarmForm());
      setFeedback({ tone: "success", message: t("savedSuccess") });
      await loadFarms();
      setTab("overview");
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const handleSaveLocation = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedLocFarmId || saving) return;
    setSaving(true);
    setFeedback(null);
    try {
      await updateFarmerFarmLocation(selectedLocFarmId, {
        farmAddress: locForm.farmAddress.trim() || undefined,
        village: locForm.village.trim() || undefined,
        taluka: locForm.taluka.trim() || undefined,
        district: locForm.district.trim() || undefined,
        state: locForm.state.trim() || undefined,
        pinCode: locForm.pinCode.trim() || undefined,
        latitude: locForm.latitude.trim() ? Number(locForm.latitude) : null,
        longitude: locForm.longitude.trim() ? Number(locForm.longitude) : null,
        locationAccuracyMeters: locForm.locationAccuracyMeters.trim()
          ? Number(locForm.locationAccuracyMeters)
          : null,
      });
      setFeedback({ tone: "success", message: t("locationSaved") });
      await loadFarms();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteFarm = async () => {
    if (!deleteTarget) return;
    const target = deleteTarget;
    setDeleteTarget(null);
    try {
      await deleteFarmerFarm(target.id);
      setFeedback({ tone: "success", message: t("deletedSuccess") });
      await loadFarms();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    }
  };

  const captureBrowserGps = () => {
    if (typeof navigator === "undefined" || !navigator.geolocation) {
      setFeedback({ tone: "error", message: t("geoUnavailable") });
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLocForm((prev) => ({
          ...prev,
          latitude: pos.coords.latitude.toFixed(6),
          longitude: pos.coords.longitude.toFixed(6),
          locationAccuracyMeters: String(Math.round(pos.coords.accuracy)),
        }));
      },
      () => {
        setFeedback({ tone: "error", message: t("geoUnavailable") });
      },
      { enableHighAccuracy: true, timeout: 8000 }
    );
  };

  if (loading) {
    return (
      <div className="mx-auto w-full max-w-6xl px-4 py-6 sm:px-6 lg:px-8">
        <FarmerLoadingState rows={4} />
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className="mx-auto w-full max-w-6xl px-4 py-6 sm:px-6 lg:px-8">
        <FarmerErrorState
          title={t("title")}
          subtitle={error ?? tCommon("loading")}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadFarms()}
        />
      </div>
    );
  }

  const farms = data.farms;
  const summary = data.summary;

  const landColumns: TableColumn<FarmerFarmItem>[] = [
    {
      key: "name",
      header: t("fields.farmName"),
      render: (f) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{f.farmName}</p>
          <p className="text-xs text-[#64748B]">{f.surveyNumber ?? tCommon("notProvided")}</p>
        </div>
      ),
    },
    {
      key: "ownership",
      header: t("fields.ownershipType"),
      render: (f) => (
        <FarmerStatusBadge tone={f.ownershipType === "OWNED" ? "success" : "info"}>
          {t(`ownershipTypes.${f.ownershipType}`)}
        </FarmerStatusBadge>
      ),
    },
    {
      key: "totalArea",
      header: t("fields.totalArea"),
      align: "right",
      render: (f) => `${formatNumber(f.totalArea, locale)} ${t(`areaUnits.${f.areaUnit}`)}`,
    },
    {
      key: "cultivated",
      header: t("fields.cultivatedArea"),
      align: "right",
      render: (f) =>
        f.cultivatedArea !== null
          ? `${formatNumber(f.cultivatedArea, locale)} ${t(`areaUnits.${f.areaUnit}`)}`
          : tCommon("notProvided"),
    },
    {
      key: "available",
      header: t("fields.availableArea"),
      align: "right",
      render: (f) =>
        f.availableArea !== null
          ? `${formatNumber(f.availableArea, locale)} ${t(`areaUnits.${f.areaUnit}`)}`
          : tCommon("notProvided"),
    },
  ];

  return (
    <div className="mx-auto w-full max-w-6xl space-y-6 px-4 py-6 sm:px-6 lg:px-8">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: tNav("items.farmDetails") },
        ]}
        actions={
          <FarmerButton onClick={startCreate}>
            <Plus className="h-4 w-4" />
            {t("addFarm")}
          </FarmerButton>
        }
      />

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <FarmerKpiCard label={t("kpis.totalFarms")} value={summary.totalFarms} icon={Tractor} />
        <FarmerKpiCard
          label={t("kpis.totalArea")}
          value={formatNumber(summary.totalAreaAcres, locale)}
          icon={Layers}
        />
        <FarmerKpiCard
          label={t("kpis.cultivatedArea")}
          value={formatNumber(summary.cultivatedAreaAcres, locale)}
          icon={Sprout}
        />
        <FarmerKpiCard
          label={t("kpis.irrigatedFarms")}
          value={summary.irrigatedFarmsCount}
          icon={Droplets}
        />
      </div>

      <FarmerTabs
        activeKey={tab}
        onChange={(k) => setTab(k as FarmTab)}
        tabs={[
          { key: "overview", label: t("tabs.overview") },
          { key: "register", label: editingId ? t("editFarm") : t("tabs.register") },
          { key: "land", label: t("tabs.land") },
          { key: "location", label: t("tabs.location") },
          { key: "infrastructure", label: t("tabs.infrastructure") },
          { key: "ownership", label: t("tabs.ownership") },
        ]}
      />

      {tab === "overview" && (
        <FarmerInfoCard title={t("tabs.overview")}>
          {farms.length === 0 ? (
            <FarmerEmptyState
              icon={Tractor}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
              action={
                <FarmerButton onClick={startCreate}>
                  <Plus className="h-4 w-4" />
                  {t("addFarm")}
                </FarmerButton>
              }
            />
          ) : (
            <div className="grid gap-4 md:grid-cols-2">
              {farms.map((f) => (
                <div
                  key={f.id}
                  className="flex flex-col justify-between rounded-2xl border border-[#E5EAE5] bg-[#F6F8F5]/70 p-4"
                >
                  <div>
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <h3 className="font-bold text-[#1E2933]">{f.farmName}</h3>
                        <p className="mt-0.5 text-xs text-[#64748B]">
                          {[f.village, f.taluka, f.district, f.state].filter(Boolean).join(", ") ||
                            f.farmAddress ||
                            tCommon("notProvided")}
                        </p>
                      </div>
                      <FarmerStatusBadge
                        tone={f.registrationStatus === "ACTIVE" ? "success" : "neutral"}
                      >
                        {f.registrationStatus}
                      </FarmerStatusBadge>
                    </div>
                    <div className="mt-3 flex flex-wrap gap-2 text-xs">
                      <FarmerStatusBadge tone="info">
                        {formatNumber(f.totalArea, locale)} {t(`areaUnits.${f.areaUnit}`)}
                      </FarmerStatusBadge>
                      <FarmerStatusBadge tone="neutral">
                        {t(`ownershipTypes.${f.ownershipType}`)}
                      </FarmerStatusBadge>
                      {f.irrigationAvailable && f.irrigationType && (
                        <FarmerStatusBadge tone="success">{f.irrigationType}</FarmerStatusBadge>
                      )}
                    </div>
                  </div>

                  <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[#E5EAE5] pt-3">
                    <span className="text-xs text-[#64748B]">
                      {f.linkedCropsCount} {tNav("items.cropsCultivation")}
                    </span>
                    <div className="flex gap-2">
                      <FarmerButton size="sm" variant="secondary" onClick={() => startEdit(f)}>
                        <Pencil className="h-3.5 w-3.5" />
                        {tCommon("edit")}
                      </FarmerButton>
                      <FarmerButton
                        size="sm"
                        variant="ghost"
                        onClick={() => setDeleteTarget(f)}
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </FarmerButton>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </FarmerInfoCard>
      )}

      {tab === "register" && (
        <FarmerInfoCard title={editingId ? t("editFarm") : t("addFarm")}>
          <form onSubmit={handleSaveFarm} className="space-y-6">
            <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
              <FarmerInput
                label={t("fields.farmName")}
                value={form.farmName}
                onChange={(e) => setForm({ ...form, farmName: e.target.value })}
                required
              />
              <FarmerSelect
                label={t("fields.ownershipType")}
                value={form.ownershipType}
                onChange={(e) =>
                  setForm({
                    ...form,
                    ownershipType: e.target.value as FarmFormState["ownershipType"],
                  })
                }
              >
                <option value="OWNED">{t("ownershipTypes.OWNED")}</option>
                <option value="LEASED">{t("ownershipTypes.LEASED")}</option>
                <option value="SHARED_CULTIVATION">{t("ownershipTypes.SHARED_CULTIVATION")}</option>
                <option value="OTHER">{t("ownershipTypes.OTHER")}</option>
              </FarmerSelect>
              <FarmerInput
                label={t("fields.surveyNumber")}
                value={form.surveyNumber}
                onChange={(e) => setForm({ ...form, surveyNumber: e.target.value })}
              />
              <FarmerInput
                label={t("fields.totalArea")}
                type="number"
                step="0.01"
                min="0.01"
                value={form.totalArea}
                onChange={(e) => setForm({ ...form, totalArea: e.target.value })}
                required
              />
              <FarmerInput
                label={t("fields.cultivatedArea")}
                type="number"
                step="0.01"
                min="0"
                value={form.cultivatedArea}
                onChange={(e) => setForm({ ...form, cultivatedArea: e.target.value })}
              />
              <div className="grid grid-cols-2 gap-3">
                <FarmerInput
                  label={t("fields.availableArea")}
                  type="number"
                  step="0.01"
                  min="0"
                  value={form.availableArea}
                  onChange={(e) => setForm({ ...form, availableArea: e.target.value })}
                />
                <FarmerSelect
                  label={t("fields.areaUnit")}
                  value={form.areaUnit}
                  onChange={(e) => setForm({ ...form, areaUnit: e.target.value })}
                >
                  <option value="ACRE">{t("areaUnits.ACRE")}</option>
                  <option value="HECTARE">{t("areaUnits.HECTARE")}</option>
                  <option value="GUNTHA">{t("areaUnits.GUNTHA")}</option>
                </FarmerSelect>
              </div>
            </div>

            {form.ownershipType !== "OWNED" && (
              <FarmerInput
                label={t("fields.leaseDetails")}
                value={form.leaseDetails}
                onChange={(e) => setForm({ ...form, leaseDetails: e.target.value })}
              />
            )}

            <div className="grid gap-4 border-t border-[#E5EAE5] pt-5 md:grid-cols-2 lg:grid-cols-3">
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
              <FarmerInput
                label={t("fields.farmAddress")}
                value={form.farmAddress}
                onChange={(e) => setForm({ ...form, farmAddress: e.target.value })}
              />
            </div>

            <div className="grid gap-4 border-t border-[#E5EAE5] pt-5 md:grid-cols-2 lg:grid-cols-3">
              <label className="flex items-center gap-2.5 text-sm font-medium text-[#1E2933]">
                <input
                  type="checkbox"
                  checked={form.irrigationAvailable}
                  onChange={(e) => setForm({ ...form, irrigationAvailable: e.target.checked })}
                  className="h-4 w-4 accent-[#168653]"
                />
                {t("fields.irrigationAvailable")}
              </label>
              <label className="flex items-center gap-2.5 text-sm font-medium text-[#1E2933]">
                <input
                  type="checkbox"
                  checked={form.protectedCultivation}
                  onChange={(e) => setForm({ ...form, protectedCultivation: e.target.checked })}
                  className="h-4 w-4 accent-[#168653]"
                />
                {t("fields.protectedCultivation")}
              </label>
              <FarmerSelect
                label={t("fields.registrationStatus")}
                value={form.registrationStatus}
                onChange={(e) =>
                  setForm({
                    ...form,
                    registrationStatus: e.target.value as "ACTIVE" | "INACTIVE",
                  })
                }
              >
                <option value="ACTIVE">{tCommon("active")}</option>
                <option value="INACTIVE">{tCommon("inactive")}</option>
              </FarmerSelect>

              <FarmerSelect
                label={t("fields.waterSource")}
                value={form.waterSource}
                onChange={(e) => setForm({ ...form, waterSource: e.target.value })}
              >
                <option value="">{tCommon("notProvided")}</option>
                <option value="BOREWELL">{t("waterSources.BOREWELL")}</option>
                <option value="WELL">{t("waterSources.WELL")}</option>
                <option value="CANAL">{t("waterSources.CANAL")}</option>
                <option value="RIVER">{t("waterSources.RIVER")}</option>
                <option value="RAINWATER">{t("waterSources.RAINWATER")}</option>
                <option value="RAINFED">{t("waterSources.RAINFED")}</option>
                <option value="OTHER">{t("waterSources.OTHER")}</option>
              </FarmerSelect>
              <FarmerSelect
                label={t("fields.irrigationType")}
                value={form.irrigationType}
                onChange={(e) => setForm({ ...form, irrigationType: e.target.value })}
              >
                <option value="">{tCommon("notProvided")}</option>
                <option value="DRIP">{t("irrigationTypes.DRIP")}</option>
                <option value="SPRINKLER">{t("irrigationTypes.SPRINKLER")}</option>
                <option value="FLOOD">{t("irrigationTypes.FLOOD")}</option>
                <option value="FURROW">{t("irrigationTypes.FURROW")}</option>
                <option value="RAINFED">{t("irrigationTypes.RAINFED")}</option>
                <option value="OTHER">{t("irrigationTypes.OTHER")}</option>
              </FarmerSelect>
              <FarmerInput
                label={t("fields.storageFacilities")}
                value={form.storageFacilities}
                onChange={(e) => setForm({ ...form, storageFacilities: e.target.value })}
              />
              <FarmerInput
                label={t("fields.farmEquipment")}
                value={form.farmEquipment}
                onChange={(e) => setForm({ ...form, farmEquipment: e.target.value })}
              />
              <FarmerInput
                label={t("fields.infrastructureNotes")}
                value={form.infrastructureNotes}
                onChange={(e) => setForm({ ...form, infrastructureNotes: e.target.value })}
              />
            </div>

            <div className="flex flex-wrap justify-end gap-2.5 border-t border-[#E5EAE5] pt-4">
              <FarmerButton
                variant="secondary"
                onClick={() => {
                  setEditingId(null);
                  setForm(emptyFarmForm());
                  setTab("overview");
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

      {tab === "land" && (
        <div className="space-y-5">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <FarmerInfoCard>
              <p className="text-xs font-medium text-[#64748B]">{t("ownershipTypes.OWNED")}</p>
              <p className="mt-1.5 text-2xl font-bold text-[#174B35] tabular-nums">
                {formatNumber(summary.ownedAreaAcres, locale)} {t("areaUnits.ACRE")}
              </p>
            </FarmerInfoCard>
            <FarmerInfoCard>
              <p className="text-xs font-medium text-[#64748B]">{t("ownershipTypes.LEASED")}</p>
              <p className="mt-1.5 text-2xl font-bold text-[#1E2933] tabular-nums">
                {formatNumber(summary.leasedAreaAcres, locale)} {t("areaUnits.ACRE")}
              </p>
            </FarmerInfoCard>
            <FarmerInfoCard>
              <p className="text-xs font-medium text-[#64748B]">
                {t("ownershipTypes.SHARED_CULTIVATION")}
              </p>
              <p className="mt-1.5 text-2xl font-bold text-[#1E2933] tabular-nums">
                {formatNumber(summary.sharedAreaAcres, locale)} {t("areaUnits.ACRE")}
              </p>
            </FarmerInfoCard>
          </div>
          <FarmerDataTable
            columns={landColumns}
            rows={farms}
            getRowKey={(f) => f.id}
            emptyTitle={t("emptyTitle")}
            emptySubtitle={t("emptySubtitle")}
          />
        </div>
      )}

      {tab === "location" && (
        <FarmerInfoCard title={t("tabs.location")} subtitle={t("privacyNotice")}>
          {farms.length === 0 ? (
            <FarmerEmptyState
              icon={MapPin}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
              action={<FarmerButton onClick={startCreate}>{t("addFarm")}</FarmerButton>}
            />
          ) : (
            <form onSubmit={handleSaveLocation} className="space-y-5">
              <div className="flex flex-col justify-between gap-3 rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 p-4 sm:flex-row sm:items-center">
                <div className="flex items-start gap-2.5 text-xs text-[#174B35]">
                  <Info className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{t("geoUnavailable")}</span>
                </div>
                <FarmerButton type="button" size="sm" variant="secondary" onClick={captureBrowserGps}>
                  <Navigation className="h-3.5 w-3.5" />
                  GPS
                </FarmerButton>
              </div>

              <FarmerSelect
                label={t("fields.farmName")}
                value={selectedLocFarmId ?? ""}
                onChange={(e) => {
                  const chosen = farms.find((f) => f.id === Number(e.target.value));
                  syncLocationEditor(chosen);
                }}
              >
                {farms.map((f) => (
                  <option key={f.id} value={f.id}>
                    {f.farmName}
                  </option>
                ))}
              </FarmerSelect>

              <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
                <FarmerInput
                  label={t("fields.village")}
                  value={locForm.village}
                  onChange={(e) => setLocForm({ ...locForm, village: e.target.value })}
                />
                <FarmerInput
                  label={t("fields.taluka")}
                  value={locForm.taluka}
                  onChange={(e) => setLocForm({ ...locForm, taluka: e.target.value })}
                />
                <FarmerInput
                  label={t("fields.district")}
                  value={locForm.district}
                  onChange={(e) => setLocForm({ ...locForm, district: e.target.value })}
                />
                <FarmerInput
                  label={t("fields.state")}
                  value={locForm.state}
                  onChange={(e) => setLocForm({ ...locForm, state: e.target.value })}
                />
                <FarmerInput
                  label={t("fields.pinCode")}
                  maxLength={6}
                  value={locForm.pinCode}
                  onChange={(e) =>
                    setLocForm({ ...locForm, pinCode: e.target.value.replace(/\D/g, "") })
                  }
                />
                <FarmerInput
                  label={t("fields.farmAddress")}
                  value={locForm.farmAddress}
                  onChange={(e) => setLocForm({ ...locForm, farmAddress: e.target.value })}
                />
                <FarmerInput
                  label={t("fields.latitude")}
                  type="number"
                  step="0.000001"
                  value={locForm.latitude}
                  onChange={(e) => setLocForm({ ...locForm, latitude: e.target.value })}
                />
                <FarmerInput
                  label={t("fields.longitude")}
                  type="number"
                  step="0.000001"
                  value={locForm.longitude}
                  onChange={(e) => setLocForm({ ...locForm, longitude: e.target.value })}
                />
                <FarmerInput
                  label={t("fields.accuracyMeters")}
                  type="number"
                  min="1"
                  value={locForm.locationAccuracyMeters}
                  onChange={(e) =>
                    setLocForm({ ...locForm, locationAccuracyMeters: e.target.value })
                  }
                />
              </div>

              <div className="flex justify-end border-t border-[#E5EAE5] pt-4">
                <FarmerButton type="submit" disabled={saving}>
                  <Compass className="h-4 w-4" />
                  {saving ? tCommon("saving") : t("updateLocation")}
                </FarmerButton>
              </div>
            </form>
          )}
        </FarmerInfoCard>
      )}

      {tab === "infrastructure" && (
        <FarmerInfoCard title={t("tabs.infrastructure")}>
          {farms.length === 0 ? (
            <FarmerEmptyState
              icon={Droplets}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
            />
          ) : (
            <div className="grid gap-4 md:grid-cols-2">
              {farms.map((f) => (
                <div key={f.id} className="rounded-2xl border border-[#E5EAE5] bg-[#F6F8F5] p-4">
                  <div className="flex items-center justify-between">
                    <h3 className="font-bold text-[#1E2933]">{f.farmName}</h3>
                    <FarmerButton size="sm" variant="ghost" onClick={() => startEdit(f)}>
                      {tCommon("edit")}
                    </FarmerButton>
                  </div>
                  <dl className="mt-3 grid grid-cols-2 gap-3 text-xs">
                    <div>
                      <dt className="text-[#64748B]">{t("fields.irrigationAvailable")}</dt>
                      <dd className="mt-0.5 font-semibold text-[#1E2933]">
                        {f.irrigationAvailable ? tCommon("yes") : tCommon("no")}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-[#64748B]">{t("fields.waterSource")}</dt>
                      <dd className="mt-0.5 font-semibold text-[#1E2933]">
                        {f.waterSource ?? tCommon("notProvided")}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-[#64748B]">{t("fields.irrigationType")}</dt>
                      <dd className="mt-0.5 font-semibold text-[#1E2933]">
                        {f.irrigationType ?? tCommon("notProvided")}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-[#64748B]">{t("fields.protectedCultivation")}</dt>
                      <dd className="mt-0.5 font-semibold text-[#1E2933]">
                        {f.protectedCultivation ? tCommon("yes") : tCommon("no")}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-[#64748B]">{t("fields.storageFacilities")}</dt>
                      <dd className="mt-0.5 font-semibold text-[#1E2933]">
                        {f.storageFacilities ?? tCommon("notProvided")}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-[#64748B]">{t("fields.farmEquipment")}</dt>
                      <dd className="mt-0.5 font-semibold text-[#1E2933]">
                        {f.farmEquipment ?? tCommon("notProvided")}
                      </dd>
                    </div>
                  </dl>
                </div>
              ))}
            </div>
          )}
        </FarmerInfoCard>
      )}

      {tab === "ownership" && (
        <FarmerInfoCard
          title={t("tabs.ownership")}
          actions={
            <FarmerButton size="sm" variant="secondary" href="/farmer/documents">
              <ShieldCheck className="h-4 w-4" />
              {tNav("items.documents")}
            </FarmerButton>
          }
        >
          {farms.length === 0 ? (
            <FarmerEmptyState
              icon={ShieldCheck}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
            />
          ) : (
            <div className="space-y-3">
              {farms.map((f) => (
                <div
                  key={f.id}
                  className="flex flex-col justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-white p-4 sm:flex-row sm:items-center"
                >
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="font-semibold text-[#1E2933]">{f.farmName}</p>
                      <FarmerStatusBadge tone={f.ownershipType === "OWNED" ? "success" : "warning"}>
                        {t(`ownershipTypes.${f.ownershipType}`)}
                      </FarmerStatusBadge>
                    </div>
                    <p className="mt-1 text-xs text-[#64748B]">
                      {t("fields.surveyNumber")}: {f.surveyNumber ?? tCommon("notProvided")}
                      {f.leaseDetails ? ` · ${f.leaseDetails}` : ""}
                    </p>
                  </div>
                  <p className="text-xs text-[#64748B]">
                    {formatShortDate(f.updatedAt, locale)}
                  </p>
                </div>
              ))}
            </div>
          )}
        </FarmerInfoCard>
      )}

      <FarmerConfirmDialog
        open={Boolean(deleteTarget)}
        title={tCommon("confirmDelete")}
        description={
          deleteTarget ? t("deletePrompt", { name: deleteTarget.farmName }) : ""
        }
        confirmLabel={tCommon("delete")}
        cancelLabel={tCommon("cancel")}
        destructive
        onConfirm={() => void handleDeleteFarm()}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
}
