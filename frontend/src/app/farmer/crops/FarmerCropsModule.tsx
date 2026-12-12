"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import {
  Activity,
  Calendar,
  History,
  Info,
  Leaf,
  Pencil,
  Plus,
  Sprout,
  Trash2,
  Wheat,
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
  FarmerSearchField,
  FarmerSelect,
  FarmerStatusBadge,
  FarmerTabs,
  type TableColumn,
} from "@/components/farmer/FarmerUi";
import { formatNumber } from "@/components/farmer/Stage3Helpers";
import { formatShortDate } from "@/lib/farmerPortalApi";
import {
  addCultivationActivity,
  createFarmerCrop,
  deleteFarmerCrop,
  fetchFarmerCrops,
  fetchFarmerFarms,
  Stage4ApiError,
  updateFarmerCrop,
  type CropUpsertPayload,
  type FarmerCropItem,
  type FarmerCropListResponse,
  type FarmerFarmItem,
} from "@/lib/farmerStage4Api";

type CropTab =
  | "overview"
  | "myCrops"
  | "register"
  | "cultivation"
  | "harvest"
  | "history";

interface CropFormState {
  farmId: string;
  productId: string;
  cropName: string;
  cropVariety: string;
  plotReference: string;
  season: "KHARIF" | "RABI" | "ZAID" | "PERENNIAL" | "ANNUAL";
  cultivatedArea: string;
  areaUnit: string;
  sowingDate: string;
  expectedHarvestDate: string;
  actualHarvestDate: string;
  growthStage: string;
  cropStatus: string;
  irrigationMethod: string;
  harvestedQuantity: string;
  harvestQuantityUnit: "" | "KG" | "QUINTAL" | "TON";
  harvestStatus: string;
  fertilizerNotes: string;
  pestDiseaseNotes: string;
  notes: string;
}

function emptyCropForm(): CropFormState {
  return {
    farmId: "",
    productId: "",
    cropName: "",
    cropVariety: "",
    plotReference: "",
    season: "KHARIF",
    cultivatedArea: "",
    areaUnit: "ACRE",
    sowingDate: "",
    expectedHarvestDate: "",
    actualHarvestDate: "",
    growthStage: "PLANNED",
    cropStatus: "PLANNED",
    irrigationMethod: "",
    harvestedQuantity: "",
    harvestQuantityUnit: "",
    harvestStatus: "PENDING",
    fertilizerNotes: "",
    pestDiseaseNotes: "",
    notes: "",
  };
}

function cropToForm(c: FarmerCropItem): CropFormState {
  return {
    farmId: c.farmId ? String(c.farmId) : "",
    productId: c.productId ? String(c.productId) : "",
    cropName: c.cropName,
    cropVariety: c.cropVariety ?? "",
    plotReference: c.plotReference ?? "",
    season: c.season,
    cultivatedArea: c.cultivatedArea !== null ? String(c.cultivatedArea) : "",
    areaUnit: c.areaUnit ?? "ACRE",
    sowingDate: c.sowingDate ?? "",
    expectedHarvestDate: c.expectedHarvestDate ?? "",
    actualHarvestDate: c.actualHarvestDate ?? "",
    growthStage: c.growthStage,
    cropStatus: c.cropStatus,
    irrigationMethod: c.irrigationMethod ?? "",
    harvestedQuantity: c.harvestedQuantity !== null ? String(c.harvestedQuantity) : "",
    harvestQuantityUnit: c.harvestQuantityUnit ?? "",
    harvestStatus: c.harvestStatus,
    fertilizerNotes: c.fertilizerNotes ?? "",
    pestDiseaseNotes: c.pestDiseaseNotes ?? "",
    notes: c.notes ?? "",
  };
}

function cropTone(status: string): "success" | "warning" | "info" | "danger" | "neutral" {
  switch (status) {
    case "ACTIVE":
      return "success";
    case "HARVESTED":
    case "COMPLETED":
      return "info";
    case "PLANNED":
      return "warning";
    case "FAILED":
      return "danger";
    default:
      return "neutral";
  }
}

export default function FarmerCropsModule() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage4.crops");
  const tCommon = useTranslations("farmer.stage4.common");
  const tNav = useTranslations("farmer.portal");
  const tStage3 = useTranslations("farmer.stage3");

  const [tab, setTab] = useState<CropTab>("overview");
  const [data, setData] = useState<FarmerCropListResponse | null>(null);
  const [farms, setFarms] = useState<FarmerFarmItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form, setForm] = useState<CropFormState>(emptyCropForm);
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<FarmerCropItem | null>(null);
  const [selectedCropId, setSelectedCropId] = useState<number | null>(null);
  const [search, setSearch] = useState("");
  const [seasonFilter, setSeasonFilter] = useState("ALL");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [historyFrom, setHistoryFrom] = useState("");
  const [historyTo, setHistoryTo] = useState("");
  const [activityForm, setActivityForm] = useState({
    activityDate: new Date().toISOString().slice(0, 10),
    activityType: "IRRIGATION",
    growthStage: "",
    description: "",
  });
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(null);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [cropRes, farmRes] = await Promise.all([fetchFarmerCrops(), fetchFarmerFarms()]);
      setData(cropRes);
      setFarms(farmRes.farms);
      if (cropRes.crops.length > 0 && (!selectedCropId || !cropRes.crops.some((c) => c.id === selectedCropId))) {
        setSelectedCropId(cropRes.crops[0].id);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("loading"));
    } finally {
      setLoading(false);
    }
  }, [selectedCropId, tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadAll();
    });
    return () => {
      cancelled = true;
    };
  }, [loadAll]);

  const crops = useMemo(() => data?.crops ?? [], [data]);
  const selectedCrop = useMemo(
    () => crops.find((c) => c.id === selectedCropId) ?? crops[0] ?? null,
    [crops, selectedCropId]
  );

  const filteredCrops = useMemo(() => {
    const q = search.trim().toLowerCase();
    return crops.filter((c) => {
      if (seasonFilter !== "ALL" && c.season !== seasonFilter) return false;
      if (statusFilter !== "ALL" && c.cropStatus !== statusFilter) return false;
      if (!q) return true;
      return (
        c.cropName.toLowerCase().includes(q) ||
        (c.cropVariety ?? "").toLowerCase().includes(q) ||
        (c.farmName ?? "").toLowerCase().includes(q)
      );
    });
  }, [crops, search, seasonFilter, statusFilter]);

  const historyRows = useMemo(() => {
    return filteredCrops.filter((c) => {
      const d = c.actualHarvestDate ?? c.sowingDate ?? c.createdAt.slice(0, 10);
      if (historyFrom && d < historyFrom) return false;
      if (historyTo && d > historyTo) return false;
      return true;
    });
  }, [filteredCrops, historyFrom, historyTo]);

  const startCreate = () => {
    setEditingId(null);
    setForm(emptyCropForm());
    setTab("register");
    setFeedback(null);
  };

  const startEdit = (crop: FarmerCropItem) => {
    setEditingId(crop.id);
    setForm(cropToForm(crop));
    setTab("register");
    setFeedback(null);
  };

  const buildPayloadFromForm = (f: CropFormState): CropUpsertPayload => ({
    farmId: f.farmId ? Number(f.farmId) : null,
    productId: f.productId ? Number(f.productId) : null,
    cropName: f.cropName.trim(),
    cropVariety: f.cropVariety.trim() || undefined,
    plotReference: f.plotReference.trim() || undefined,
    season: f.season,
    cultivatedArea: f.cultivatedArea.trim() ? Number(f.cultivatedArea) : null,
    areaUnit: f.areaUnit,
    sowingDate: f.sowingDate || null,
    expectedHarvestDate: f.expectedHarvestDate || null,
    actualHarvestDate: f.actualHarvestDate || null,
    growthStage: f.growthStage || undefined,
    cropStatus: f.cropStatus || undefined,
    irrigationMethod: f.irrigationMethod.trim() || undefined,
    harvestedQuantity: f.harvestedQuantity.trim() ? Number(f.harvestedQuantity) : null,
    harvestQuantityUnit: f.harvestQuantityUnit || null,
    harvestStatus: f.harvestStatus || undefined,
    fertilizerNotes: f.fertilizerNotes.trim() || undefined,
    pestDiseaseNotes: f.pestDiseaseNotes.trim() || undefined,
    notes: f.notes.trim() || undefined,
  });

  const handleSaveCrop = async (e: React.FormEvent) => {
    e.preventDefault();
    if (saving) return;

    if (!form.cropName.trim()) {
      setFeedback({ tone: "error", message: `${t("fields.cropName")} required` });
      return;
    }
    if (form.sowingDate && form.expectedHarvestDate && form.expectedHarvestDate < form.sowingDate) {
      setFeedback({
        tone: "error",
        message: `${t("fields.expectedHarvestDate")} >= ${t("fields.sowingDate")}`,
      });
      return;
    }
    if (form.sowingDate && form.actualHarvestDate && form.actualHarvestDate < form.sowingDate) {
      setFeedback({
        tone: "error",
        message: `${t("fields.actualHarvestDate")} >= ${t("fields.sowingDate")}`,
      });
      return;
    }

    setSaving(true);
    setFeedback(null);
    try {
      const payload = buildPayloadFromForm(form);
      const saved = editingId
        ? await updateFarmerCrop(editingId, payload)
        : await createFarmerCrop(payload);
      setEditingId(null);
      setForm(emptyCropForm());
      setSelectedCropId(saved.id);
      setFeedback({ tone: "success", message: t("savedSuccess") });
      await loadAll();
      setTab("myCrops");
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const handleLogActivity = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedCrop || saving) return;
    if (!activityForm.description.trim()) {
      setFeedback({ tone: "error", message: `${t("fields.activityDescription")} required` });
      return;
    }
    setSaving(true);
    setFeedback(null);
    try {
      await addCultivationActivity(selectedCrop.id, {
        activityDate: activityForm.activityDate,
        activityType: activityForm.activityType,
        growthStage: activityForm.growthStage || undefined,
        description: activityForm.description.trim(),
      });
      setActivityForm((prev) => ({ ...prev, description: "", growthStage: "" }));
      setFeedback({ tone: "success", message: t("activitySaved") });
      await loadAll();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const handleQuickHarvestSave = async (
    crop: FarmerCropItem,
    updates: Partial<CropFormState>
  ) => {
    setSaving(true);
    setFeedback(null);
    try {
      const merged = { ...cropToForm(crop), ...updates };
      await updateFarmerCrop(crop.id, buildPayloadFromForm(merged));
      setFeedback({ tone: "success", message: t("savedSuccess") });
      await loadAll();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteCrop = async () => {
    if (!deleteTarget) return;
    const target = deleteTarget;
    setDeleteTarget(null);
    try {
      await deleteFarmerCrop(target.id);
      setFeedback({ tone: "success", message: t("deletedSuccess") });
      await loadAll();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    }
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
          onRetry={() => void loadAll()}
        />
      </div>
    );
  }

  const summary = data.summary;

  const historyColumns: TableColumn<FarmerCropItem>[] = [
    {
      key: "crop",
      header: t("fields.cropName"),
      render: (c) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{c.cropName}</p>
          <p className="text-xs text-[#64748B]">
            {c.cropVariety ?? tCommon("notProvided")} · {t(`seasons.${c.season}`)}
          </p>
        </div>
      ),
    },
    {
      key: "farm",
      header: t("fields.farm"),
      render: (c) => c.farmName ?? tCommon("notProvided"),
    },
    {
      key: "dates",
      header: t("fields.sowingDate"),
      render: (c) => (
        <div className="text-xs">
          <p>{c.sowingDate ? formatShortDate(c.sowingDate, locale) : tCommon("notProvided")}</p>
          <p className="text-[#64748B]">
            {c.actualHarvestDate
              ? formatShortDate(c.actualHarvestDate, locale)
              : c.expectedHarvestDate
              ? formatShortDate(c.expectedHarvestDate, locale)
              : tCommon("notProvided")}
          </p>
        </div>
      ),
    },
    {
      key: "production",
      header: t("fields.harvestedQuantity"),
      align: "right",
      render: (c) =>
        c.harvestedQuantity !== null
          ? `${formatNumber(c.harvestedQuantity, locale)} ${
              c.harvestQuantityUnit ? tStage3(`statuses.${c.harvestQuantityUnit}`) : ""
            }`
          : tCommon("notProvided"),
    },
    {
      key: "status",
      header: t("fields.cropStatus"),
      render: (c) => (
        <FarmerStatusBadge tone={cropTone(c.cropStatus)}>
          {t(`statuses.${c.cropStatus}`)}
        </FarmerStatusBadge>
      ),
    },
  ];

  return (
    <div className="mx-auto w-full max-w-6xl space-y-6 px-4 py-6 sm:px-6 lg:px-8">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: tNav("items.cropsCultivation") },
        ]}
        actions={
          <FarmerButton onClick={startCreate}>
            <Plus className="h-4 w-4" />
            {t("addCrop")}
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
        <FarmerKpiCard label={t("kpis.totalCrops")} value={summary.totalCrops} icon={Sprout} />
        <FarmerKpiCard label={t("kpis.activeCrops")} value={summary.activeCrops} icon={Leaf} />
        <FarmerKpiCard label={t("kpis.plannedCrops")} value={summary.plannedCrops} icon={Calendar} />
        <FarmerKpiCard
          label={t("kpis.upcomingHarvests")}
          value={summary.upcomingHarvestsCount}
          icon={Wheat}
        />
      </div>

      <FarmerTabs
        activeKey={tab}
        onChange={(k) => setTab(k as CropTab)}
        tabs={[
          { key: "overview", label: t("tabs.overview") },
          { key: "myCrops", label: t("tabs.myCrops") },
          { key: "register", label: editingId ? t("editCrop") : t("tabs.register") },
          { key: "cultivation", label: t("tabs.cultivation") },
          { key: "harvest", label: t("tabs.harvest") },
          { key: "history", label: t("tabs.history") },
        ]}
      />

      {tab === "overview" && (
        <FarmerInfoCard title={t("tabs.overview")}>
          {crops.length === 0 ? (
            <FarmerEmptyState
              icon={Sprout}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
              action={
                <FarmerButton onClick={startCreate}>
                  <Plus className="h-4 w-4" />
                  {t("addCrop")}
                </FarmerButton>
              }
            />
          ) : (
            <div className="grid gap-4 md:grid-cols-2">
              {crops.slice(0, 6).map((c) => (
                <div
                  key={c.id}
                  className="flex flex-col justify-between rounded-2xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-4"
                >
                  <div>
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <h3 className="font-bold text-[#1E2933]">
                          {c.cropName}
                          {c.cropVariety ? ` (${c.cropVariety})` : ""}
                        </h3>
                        <p className="mt-0.5 text-xs text-[#64748B]">
                          {c.farmName ?? tCommon("notProvided")} · {t(`seasons.${c.season}`)}
                        </p>
                      </div>
                      <FarmerStatusBadge tone={cropTone(c.cropStatus)}>
                        {t(`statuses.${c.cropStatus}`)}
                      </FarmerStatusBadge>
                    </div>
                    <div className="mt-3 flex flex-wrap gap-2 text-xs text-[#64748B]">
                      <span>{t(`growthStages.${c.growthStage}`)}</span>
                      {c.cultivatedArea !== null && (
                        <span>
                          · {formatNumber(c.cultivatedArea, locale)} {c.areaUnit}
                        </span>
                      )}
                      {c.expectedHarvestDate && (
                        <span>· {formatShortDate(c.expectedHarvestDate, locale)}</span>
                      )}
                    </div>
                  </div>
                  <div className="mt-4 flex flex-wrap gap-2 border-t border-[#E5EAE5] pt-3">
                    <FarmerButton
                      size="sm"
                      variant="secondary"
                      onClick={() => {
                        setSelectedCropId(c.id);
                        setTab("cultivation");
                      }}
                    >
                      <Activity className="h-3.5 w-3.5" />
                      {t("tabs.cultivation")}
                    </FarmerButton>
                    <FarmerButton size="sm" variant="ghost" onClick={() => startEdit(c)}>
                      <Pencil className="h-3.5 w-3.5" />
                      {tCommon("edit")}
                    </FarmerButton>
                  </div>
                </div>
              ))}
            </div>
          )}
        </FarmerInfoCard>
      )}

      {tab === "myCrops" && (
        <FarmerInfoCard title={t("tabs.myCrops")}>
          <div className="mb-4 grid gap-3 sm:grid-cols-3">
            <FarmerSearchField
              value={search}
              onChange={setSearch}
              placeholder={tCommon("search")}
            />
            <FarmerSelect
              label={t("fields.season")}
              value={seasonFilter}
              onChange={(e) => setSeasonFilter(e.target.value)}
            >
              <option value="ALL">{tCommon("all")}</option>
              <option value="KHARIF">{t("seasons.KHARIF")}</option>
              <option value="RABI">{t("seasons.RABI")}</option>
              <option value="ZAID">{t("seasons.ZAID")}</option>
              <option value="PERENNIAL">{t("seasons.PERENNIAL")}</option>
              <option value="ANNUAL">{t("seasons.ANNUAL")}</option>
            </FarmerSelect>
            <FarmerSelect
              label={t("fields.cropStatus")}
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
            >
              <option value="ALL">{tCommon("all")}</option>
              <option value="PLANNED">{t("statuses.PLANNED")}</option>
              <option value="ACTIVE">{t("statuses.ACTIVE")}</option>
              <option value="HARVESTED">{t("statuses.HARVESTED")}</option>
              <option value="COMPLETED">{t("statuses.COMPLETED")}</option>
              <option value="FAILED">{t("statuses.FAILED")}</option>
            </FarmerSelect>
          </div>

          {filteredCrops.length === 0 ? (
            <FarmerEmptyState
              icon={Sprout}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
              action={<FarmerButton onClick={startCreate}>{t("addCrop")}</FarmerButton>}
            />
          ) : (
            <div className="space-y-3">
              {filteredCrops.map((c) => (
                <div
                  key={c.id}
                  className="flex flex-col justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-white p-4 sm:flex-row sm:items-center"
                >
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="font-bold text-[#1E2933]">{c.cropName}</p>
                      {c.cropVariety && (
                        <span className="text-xs text-[#64748B]">({c.cropVariety})</span>
                      )}
                      <FarmerStatusBadge tone={cropTone(c.cropStatus)}>
                        {t(`statuses.${c.cropStatus}`)}
                      </FarmerStatusBadge>
                      <FarmerStatusBadge tone="neutral">
                        {t(`growthStages.${c.growthStage}`)}
                      </FarmerStatusBadge>
                    </div>
                    <p className="mt-1 text-xs text-[#64748B]">
                      {c.farmName ?? tCommon("notProvided")}
                      {c.plotReference ? ` · ${c.plotReference}` : ""} ·{" "}
                      {t(`seasons.${c.season}`)}
                      {c.sowingDate ? ` · ${formatShortDate(c.sowingDate, locale)}` : ""}
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <FarmerButton
                      size="sm"
                      variant="secondary"
                      onClick={() => {
                        setSelectedCropId(c.id);
                        setTab("cultivation");
                      }}
                    >
                      {t("tabs.cultivation")}
                    </FarmerButton>
                    <FarmerButton size="sm" variant="secondary" onClick={() => startEdit(c)}>
                      <Pencil className="h-3.5 w-3.5" />
                      {tCommon("edit")}
                    </FarmerButton>
                    <FarmerButton size="sm" variant="ghost" onClick={() => setDeleteTarget(c)}>
                      <Trash2 className="h-3.5 w-3.5" />
                    </FarmerButton>
                  </div>
                </div>
              ))}
            </div>
          )}
        </FarmerInfoCard>
      )}

      {tab === "register" && (
        <FarmerInfoCard title={editingId ? t("editCrop") : t("addCrop")}>
          <form onSubmit={handleSaveCrop} className="space-y-5">
            <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
              <FarmerSelect
                label={t("fields.catalogCrop")}
                value={form.productId}
                onChange={(e) => {
                  const prodId = e.target.value;
                  const match = data.productOptions.find((p) => String(p.id) === prodId);
                  setForm({
                    ...form,
                    productId: prodId,
                    cropName: match ? match.name : form.cropName,
                  });
                }}
              >
                <option value="">{tCommon("notProvided")}</option>
                {data.productOptions.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </FarmerSelect>
              <FarmerInput
                label={t("fields.cropName")}
                value={form.cropName}
                onChange={(e) => setForm({ ...form, cropName: e.target.value })}
                required
              />
              <FarmerInput
                label={t("fields.cropVariety")}
                value={form.cropVariety}
                onChange={(e) => setForm({ ...form, cropVariety: e.target.value })}
              />
              <FarmerSelect
                label={t("fields.farm")}
                value={form.farmId}
                onChange={(e) => setForm({ ...form, farmId: e.target.value })}
              >
                <option value="">{tCommon("notProvided")}</option>
                {farms.map((f) => (
                  <option key={f.id} value={f.id}>
                    {f.farmName}
                  </option>
                ))}
              </FarmerSelect>
              <FarmerInput
                label={t("fields.plotReference")}
                value={form.plotReference}
                onChange={(e) => setForm({ ...form, plotReference: e.target.value })}
              />
              <FarmerSelect
                label={t("fields.season")}
                value={form.season}
                onChange={(e) =>
                  setForm({ ...form, season: e.target.value as CropFormState["season"] })
                }
              >
                <option value="KHARIF">{t("seasons.KHARIF")}</option>
                <option value="RABI">{t("seasons.RABI")}</option>
                <option value="ZAID">{t("seasons.ZAID")}</option>
                <option value="PERENNIAL">{t("seasons.PERENNIAL")}</option>
                <option value="ANNUAL">{t("seasons.ANNUAL")}</option>
              </FarmerSelect>
              <div className="grid grid-cols-2 gap-3">
                <FarmerInput
                  label={t("fields.cultivatedArea")}
                  type="number"
                  step="0.01"
                  min="0.01"
                  value={form.cultivatedArea}
                  onChange={(e) => setForm({ ...form, cultivatedArea: e.target.value })}
                />
                <FarmerSelect
                  label={t("fields.areaUnit")}
                  value={form.areaUnit}
                  onChange={(e) => setForm({ ...form, areaUnit: e.target.value })}
                >
                  <option value="ACRE">ACRE</option>
                  <option value="HECTARE">HECTARE</option>
                  <option value="GUNTHA">GUNTHA</option>
                </FarmerSelect>
              </div>
              <FarmerInput
                label={t("fields.sowingDate")}
                type="date"
                value={form.sowingDate}
                onChange={(e) => setForm({ ...form, sowingDate: e.target.value })}
              />
              <FarmerInput
                label={t("fields.expectedHarvestDate")}
                type="date"
                value={form.expectedHarvestDate}
                onChange={(e) => setForm({ ...form, expectedHarvestDate: e.target.value })}
              />
              <FarmerSelect
                label={t("fields.cropStatus")}
                value={form.cropStatus}
                onChange={(e) => setForm({ ...form, cropStatus: e.target.value })}
              >
                <option value="PLANNED">{t("statuses.PLANNED")}</option>
                <option value="ACTIVE">{t("statuses.ACTIVE")}</option>
                <option value="HARVESTED">{t("statuses.HARVESTED")}</option>
                <option value="COMPLETED">{t("statuses.COMPLETED")}</option>
                <option value="FAILED">{t("statuses.FAILED")}</option>
              </FarmerSelect>
              <FarmerSelect
                label={t("fields.growthStage")}
                value={form.growthStage}
                onChange={(e) => setForm({ ...form, growthStage: e.target.value })}
              >
                <option value="PLANNED">{t("growthStages.PLANNED")}</option>
                <option value="LAND_PREPARATION">{t("growthStages.LAND_PREPARATION")}</option>
                <option value="SOWN">{t("growthStages.SOWN")}</option>
                <option value="VEGETATIVE">{t("growthStages.VEGETATIVE")}</option>
                <option value="FLOWERING">{t("growthStages.FLOWERING")}</option>
                <option value="FRUITING">{t("growthStages.FRUITING")}</option>
                <option value="MATURITY">{t("growthStages.MATURITY")}</option>
                <option value="HARVESTED">{t("growthStages.HARVESTED")}</option>
              </FarmerSelect>
              <FarmerInput
                label={t("fields.irrigationMethod")}
                value={form.irrigationMethod}
                onChange={(e) => setForm({ ...form, irrigationMethod: e.target.value })}
              />
            </div>

            <div className="grid gap-4 md:grid-cols-2">
              <FarmerInput
                label={t("fields.fertilizerNotes")}
                value={form.fertilizerNotes}
                onChange={(e) => setForm({ ...form, fertilizerNotes: e.target.value })}
              />
              <FarmerInput
                label={t("fields.pestDiseaseNotes")}
                value={form.pestDiseaseNotes}
                onChange={(e) => setForm({ ...form, pestDiseaseNotes: e.target.value })}
              />
            </div>
            <FarmerInput
              label={t("fields.notes")}
              value={form.notes}
              onChange={(e) => setForm({ ...form, notes: e.target.value })}
            />

            <div className="flex flex-wrap justify-end gap-2.5 border-t border-[#E5EAE5] pt-4">
              <FarmerButton
                variant="secondary"
                onClick={() => {
                  setEditingId(null);
                  setForm(emptyCropForm());
                  setTab("myCrops");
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

      {tab === "cultivation" && (
        <div className="grid gap-6 lg:grid-cols-12">
          <div className="lg:col-span-5">
            <FarmerInfoCard title={t("logActivity")}>
              {crops.length === 0 ? (
                <FarmerEmptyState
                  icon={Activity}
                  title={t("emptyTitle")}
                  subtitle={t("emptySubtitle")}
                />
              ) : (
                <form onSubmit={handleLogActivity} className="space-y-4">
                  <FarmerSelect
                    label={t("fields.cropName")}
                    value={selectedCrop?.id ?? ""}
                    onChange={(e) => setSelectedCropId(Number(e.target.value))}
                  >
                    {crops.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.cropName} ({t(`seasons.${c.season}`)})
                      </option>
                    ))}
                  </FarmerSelect>
                  <FarmerInput
                    label={t("fields.activityDate")}
                    type="date"
                    value={activityForm.activityDate}
                    onChange={(e) =>
                      setActivityForm({ ...activityForm, activityDate: e.target.value })
                    }
                    required
                  />
                  <FarmerSelect
                    label={t("fields.activityType")}
                    value={activityForm.activityType}
                    onChange={(e) =>
                      setActivityForm({ ...activityForm, activityType: e.target.value })
                    }
                  >
                    <option value="SOWING">{t("activityTypes.SOWING")}</option>
                    <option value="IRRIGATION">{t("activityTypes.IRRIGATION")}</option>
                    <option value="FERTILIZATION">{t("activityTypes.FERTILIZATION")}</option>
                    <option value="PEST_OBSERVATION">{t("activityTypes.PEST_OBSERVATION")}</option>
                    <option value="WEEDING">{t("activityTypes.WEEDING")}</option>
                    <option value="INSPECTION">{t("activityTypes.INSPECTION")}</option>
                    <option value="HARVEST">{t("activityTypes.HARVEST")}</option>
                    <option value="OTHER">{t("activityTypes.OTHER")}</option>
                  </FarmerSelect>
                  <FarmerSelect
                    label={t("fields.growthStage")}
                    value={activityForm.growthStage}
                    onChange={(e) =>
                      setActivityForm({ ...activityForm, growthStage: e.target.value })
                    }
                  >
                    <option value="">{tCommon("notProvided")}</option>
                    <option value="SOWN">{t("growthStages.SOWN")}</option>
                    <option value="VEGETATIVE">{t("growthStages.VEGETATIVE")}</option>
                    <option value="FLOWERING">{t("growthStages.FLOWERING")}</option>
                    <option value="FRUITING">{t("growthStages.FRUITING")}</option>
                    <option value="MATURITY">{t("growthStages.MATURITY")}</option>
                    <option value="HARVESTED">{t("growthStages.HARVESTED")}</option>
                  </FarmerSelect>
                  <FarmerInput
                    label={t("fields.activityDescription")}
                    value={activityForm.description}
                    onChange={(e) =>
                      setActivityForm({ ...activityForm, description: e.target.value })
                    }
                    required
                  />
                  <FarmerButton type="submit" disabled={saving} className="w-full">
                    {saving ? tCommon("saving") : t("logActivity")}
                  </FarmerButton>
                </form>
              )}
            </FarmerInfoCard>
          </div>

          <div className="lg:col-span-7">
            <FarmerInfoCard
              title={selectedCrop ? selectedCrop.cropName : t("tabs.cultivation")}
              subtitle={selectedCrop ? t(`growthStages.${selectedCrop.growthStage}`) : undefined}
            >
              {!selectedCrop ? (
                <FarmerEmptyState
                  icon={Sprout}
                  title={t("emptyTitle")}
                  subtitle={t("emptySubtitle")}
                />
              ) : (
                <div className="space-y-4">
                  <div className="grid gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3.5 text-xs sm:grid-cols-2">
                    <div>
                      <p className="text-[#64748B]">{t("fields.fertilizerNotes")}</p>
                      <p className="mt-0.5 font-medium text-[#1E2933]">
                        {selectedCrop.fertilizerNotes ?? tCommon("notProvided")}
                      </p>
                    </div>
                    <div>
                      <p className="text-[#64748B]">{t("fields.pestDiseaseNotes")}</p>
                      <p className="mt-0.5 font-medium text-[#1E2933]">
                        {selectedCrop.pestDiseaseNotes ?? tCommon("notProvided")}
                      </p>
                    </div>
                  </div>

                  {selectedCrop.activities.length === 0 ? (
                    <FarmerEmptyState
                      icon={History}
                      title={t("tabs.cultivation")}
                      subtitle={t("emptySubtitle")}
                    />
                  ) : (
                    <ul className="space-y-2.5">
                      {selectedCrop.activities.map((act) => (
                        <li
                          key={act.id}
                          className="rounded-xl border border-[#E5EAE5] bg-white p-3.5"
                        >
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <FarmerStatusBadge tone="info">
                              {t(`activityTypes.${act.activityType}`)}
                            </FarmerStatusBadge>
                            <span className="text-xs text-[#64748B]">
                              {formatShortDate(act.activityDate, locale)}
                            </span>
                          </div>
                          <p className="mt-1.5 text-sm text-[#1E2933]">{act.description}</p>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              )}
            </FarmerInfoCard>
          </div>
        </div>
      )}

      {tab === "harvest" && (
        <FarmerInfoCard title={t("tabs.harvest")}>
          <div className="mb-4 flex items-start gap-2.5 rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 px-4 py-3 text-xs text-[#174B35]">
            <Info className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{t("harvestNotice")}</span>
          </div>

          {crops.length === 0 ? (
            <FarmerEmptyState
              icon={Wheat}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
            />
          ) : (
            <div className="space-y-3">
              {crops.map((c) => (
                <HarvestRowEditor
                  key={c.id}
                  crop={c}
                  saving={saving}
                  onSave={(updates) => void handleQuickHarvestSave(c, updates)}
                  t={t}
                  tCommon={tCommon}
                  tStage3={tStage3}
                />
              ))}
            </div>
          )}
        </FarmerInfoCard>
      )}

      {tab === "history" && (
        <div className="space-y-4">
          <FarmerInfoCard>
            <div className="grid gap-3 sm:grid-cols-3">
              <FarmerSearchField
                value={search}
                onChange={setSearch}
                placeholder={tCommon("search")}
              />
              <FarmerInput
                label="From"
                type="date"
                value={historyFrom}
                onChange={(e) => setHistoryFrom(e.target.value)}
              />
              <FarmerInput
                label="To"
                type="date"
                value={historyTo}
                onChange={(e) => setHistoryTo(e.target.value)}
              />
            </div>
          </FarmerInfoCard>
          <FarmerDataTable
            columns={historyColumns}
            rows={historyRows}
            getRowKey={(c) => c.id}
            emptyTitle={t("emptyTitle")}
            emptySubtitle={t("emptySubtitle")}
          />
        </div>
      )}

      <FarmerConfirmDialog
        open={Boolean(deleteTarget)}
        title={tCommon("confirmDelete")}
        description={
          deleteTarget ? t("deletePrompt", { name: deleteTarget.cropName }) : ""
        }
        confirmLabel={tCommon("delete")}
        cancelLabel={tCommon("cancel")}
        destructive
        onConfirm={() => void handleDeleteCrop()}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
}

function HarvestRowEditor({
  crop,
  saving,
  onSave,
  t,
  tCommon,
  tStage3,
}: {
  crop: FarmerCropItem;
  saving: boolean;
  onSave: (updates: Partial<CropFormState>) => void;
  t: (k: string) => string;
  tCommon: (k: string) => string;
  tStage3: (k: string) => string;
}) {
  const [actualDate, setActualDate] = useState(crop.actualHarvestDate ?? "");
  const [qty, setQty] = useState(
    crop.harvestedQuantity !== null ? String(crop.harvestedQuantity) : ""
  );
  const [unit, setUnit] = useState<"" | "KG" | "QUINTAL" | "TON">(
    crop.harvestQuantityUnit ?? "KG"
  );
  const [status, setStatus] = useState<string>(crop.harvestStatus ?? "PENDING");

  return (
    <div className="rounded-xl border border-[#E5EAE5] bg-white p-4">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="font-bold text-[#1E2933]">{crop.cropName}</p>
          <p className="text-xs text-[#64748B]">
            {crop.farmName ?? tCommon("notProvided")} · {t(`seasons.${crop.season}`)}
          </p>
        </div>
        <FarmerStatusBadge tone={status === "COMPLETED" ? "success" : "warning"}>
          {t(`harvestStatuses.${status}`)}
        </FarmerStatusBadge>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5 lg:items-end">
        <FarmerInput
          label={t("fields.actualHarvestDate")}
          type="date"
          value={actualDate}
          onChange={(e) => setActualDate(e.target.value)}
        />
        <FarmerInput
          label={t("fields.harvestedQuantity")}
          type="number"
          step="0.01"
          min="0"
          value={qty}
          onChange={(e) => setQty(e.target.value)}
        />
        <FarmerSelect
          label={t("fields.harvestQuantityUnit")}
          value={unit}
          onChange={(e) => setUnit(e.target.value as "" | "KG" | "QUINTAL" | "TON")}
        >
          <option value="KG">{tStage3("statuses.KG")}</option>
          <option value="QUINTAL">{tStage3("statuses.QUINTAL")}</option>
          <option value="TON">{tStage3("statuses.TON")}</option>
        </FarmerSelect>
        <FarmerSelect
          label={t("fields.harvestStatus")}
          value={status}
          onChange={(e) => setStatus(e.target.value)}
        >
          <option value="PENDING">{t("harvestStatuses.PENDING")}</option>
          <option value="PARTIAL">{t("harvestStatuses.PARTIAL")}</option>
          <option value="COMPLETED">{t("harvestStatuses.COMPLETED")}</option>
          <option value="NOT_HARVESTED">{t("harvestStatuses.NOT_HARVESTED")}</option>
        </FarmerSelect>
        <FarmerButton
          size="md"
          disabled={saving}
          onClick={() =>
            onSave({
              actualHarvestDate: actualDate,
              harvestedQuantity: qty,
              harvestQuantityUnit: unit,
              harvestStatus: status,
              cropStatus: status === "COMPLETED" ? "HARVESTED" : crop.cropStatus,
              growthStage: status === "COMPLETED" ? "HARVESTED" : crop.growthStage,
            })
          }
        >
          {tCommon("saveChanges")}
        </FarmerButton>
      </div>
    </div>
  );
}
