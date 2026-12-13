"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import {
  CheckCircle2,
  Edit3,
  MapPin,
  Phone,
  Plus,
  ShieldAlert,
  Star,
  Trash2,
  User,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  createBuyerAddress,
  deleteBuyerAddress,
  fetchBuyerAddresses,
  setDefaultBuyerAddress,
  updateBuyerAddress,
  type BuyerDeliveryAddressDto,
} from "@/lib/buyerStage4Api";
import {
  BuyerButton,
  BuyerEmptyState,
  BuyerErrorState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";

interface AddressFormState {
  label: string;
  contactPerson: string;
  phoneNumber: string;
  buildingPremises: string;
  streetLocality: string;
  cityTownVillage: string;
  district: string;
  state: string;
  pinCode: string;
  country: string;
  deliveryInstructions: string;
  isDefault: boolean;
}

const EMPTY_FORM: AddressFormState = {
  label: "",
  contactPerson: "",
  phoneNumber: "",
  buildingPremises: "",
  streetLocality: "",
  cityTownVillage: "",
  district: "",
  state: "",
  pinCode: "",
  country: "India",
  deliveryInstructions: "",
  isDefault: false,
};

export default function BuyerDeliveryAddressesPage() {
  const tAddr = useTranslations("buyer.profile.addresses");
  const tActions = useTranslations("buyer.profile.actions");
  const tVal = useTranslations("buyer.profile.validation");
  const tCommon = useTranslations("common");

  const [addresses, setAddresses] = useState<BuyerDeliveryAddressDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form, setForm] = useState<AddressFormState>(EMPTY_FORM);

  const refresh = useCallback(async () => {
    try {
      const list = await fetchBuyerAddresses();
      setAddresses(list);
      setError(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [tCommon]);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const list = await fetchBuyerAddresses();
        if (!active) return;
        setAddresses(list);
        setError(null);
      } catch (err) {
        if (!active) return;
        setError(err instanceof Error ? err.message : tCommon("retry"));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, [tCommon]);

  function openCreateForm() {
    setEditingId(null);
    setForm({
      ...EMPTY_FORM,
      isDefault: addresses.length === 0,
    });
    setError(null);
    setNotice(null);
    setFormOpen(true);
  }

  function openEditForm(addr: BuyerDeliveryAddressDto) {
    setEditingId(addr.id);
    setForm({
      label: addr.label || "",
      contactPerson: addr.contactPerson || "",
      phoneNumber: addr.phoneNumber || "",
      buildingPremises: addr.buildingPremises || "",
      streetLocality: addr.streetLocality || "",
      cityTownVillage: addr.cityTownVillage || "",
      district: addr.district || "",
      state: addr.state || "",
      pinCode: addr.pinCode || "",
      country: addr.country || "India",
      deliveryInstructions: addr.deliveryInstructions || "",
      isDefault: addr.isDefault,
    });
    setError(null);
    setNotice(null);
    setFormOpen(true);
  }

  function validate(): string | null {
    if (
      !form.label.trim() ||
      !form.contactPerson.trim() ||
      !form.phoneNumber.trim() ||
      !form.cityTownVillage.trim() ||
      !form.state.trim() ||
      !form.pinCode.trim()
    ) {
      return tVal("required");
    }
    if (!/^\+?[0-9\-\s]{7,15}$/.test(form.phoneNumber.trim())) {
      return tVal("phoneInvalid");
    }
    if (!/^[1-9][0-9]{5}$/.test(form.pinCode.trim())) {
      return tVal("pinCodeInvalid");
    }
    return null;
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const validationError = validate();
    if (validationError) {
      setError(validationError);
      return;
    }

    setSaving(true);
    setError(null);
    setNotice(null);
    const payload = {
      label: form.label.trim(),
      contactPerson: form.contactPerson.trim(),
      phoneNumber: form.phoneNumber.trim(),
      buildingPremises: form.buildingPremises.trim() || undefined,
      streetLocality: form.streetLocality.trim() || undefined,
      cityTownVillage: form.cityTownVillage.trim(),
      district: form.district.trim() || undefined,
      state: form.state.trim(),
      pinCode: form.pinCode.trim(),
      country: form.country.trim() || "India",
      deliveryInstructions: form.deliveryInstructions.trim() || undefined,
      isDefault: form.isDefault,
    };

    try {
      if (editingId !== null) {
        await updateBuyerAddress(editingId, payload);
      } else {
        await createBuyerAddress(payload);
      }
      setFormOpen(false);
      setEditingId(null);
      setForm(EMPTY_FORM);
      setNotice(tAddr("addressSaved"));
      await refresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setSaving(false);
    }
  }

  async function handleSetDefault(addressId: number) {
    setBusyId(addressId);
    setError(null);
    setNotice(null);
    try {
      await setDefaultBuyerAddress(addressId);
      setNotice(tAddr("addressSaved"));
      await refresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setBusyId(null);
    }
  }

  async function handleDelete(addr: BuyerDeliveryAddressDto) {
    if (addr.referencedByOrders) {
      setError(tAddr("cannotDeleteReferenced"));
      return;
    }
    setBusyId(addr.id);
    setError(null);
    setNotice(null);
    try {
      await deleteBuyerAddress(addr.id);
      setNotice(tAddr("addressDeleted"));
      await refresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="mx-auto max-w-6xl space-y-6 p-4 sm:p-6 lg:p-8">
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <BuyerSectionHeader
          eyebrow="Procurement Logistics"
          title={tAddr("title")}
          subtitle={tAddr("subtitle")}
          action={
            <BuyerButton onClick={openCreateForm}>
              <Plus className="h-4 w-4" />
              {tAddr("addAddress")}
            </BuyerButton>
          }
        />

        <div className="mt-4 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-4 py-3 text-xs text-[#64748B]">
          Existing procurement orders retain their historical delivery address snapshots even if you update or add new warehouse locations.
        </div>
      </section>

      {error && (
        <BuyerErrorState
          message={error}
          onRetry={refresh}
          retryLabel={tCommon("retry")}
        />
      )}

      {notice && (
        <div className="flex items-center gap-2 rounded-xl border border-[#168653]/25 bg-[#EAF7EF] px-4 py-3 text-sm font-medium text-[#174B35]">
          <CheckCircle2 className="h-4 w-4 shrink-0 text-[#168653]" />
          <span>{notice}</span>
        </div>
      )}

      {formOpen && (
        <form
          onSubmit={handleSubmit}
          className="rounded-2xl border border-[#168653]/30 bg-white p-5 sm:p-6 space-y-5 shadow-[0_10px_28px_-14px_rgba(23,75,53,0.18)]"
        >
          <div className="flex items-center justify-between border-b border-[#E5EAE5] pb-3">
            <h2 className="text-base font-bold text-[#174B35]">
              {editingId !== null ? tAddr("editAddress") : tAddr("addAddress")}
            </h2>
            <button
              type="button"
              onClick={() => {
                setFormOpen(false);
                setEditingId(null);
              }}
              className="text-xs font-semibold text-[#64748B] hover:text-[#174B35]"
            >
              {tActions("close")}
            </button>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("label")} *</span>
              <input
                type="text"
                required
                value={form.label}
                onChange={(e) => setForm({ ...form, label: e.target.value })}
                placeholder="e.g. Pune Cold Storage Hub"
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("contactPerson")} *</span>
              <input
                type="text"
                required
                value={form.contactPerson}
                onChange={(e) => setForm({ ...form, contactPerson: e.target.value })}
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("phoneNumber")} *</span>
              <input
                type="tel"
                required
                value={form.phoneNumber}
                onChange={(e) => setForm({ ...form, phoneNumber: e.target.value })}
                placeholder="+91 9876543210"
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5 sm:col-span-2 lg:col-span-1">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("buildingPremises")}</span>
              <input
                type="text"
                value={form.buildingPremises}
                onChange={(e) => setForm({ ...form, buildingPremises: e.target.value })}
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5 sm:col-span-2">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("streetLocality")}</span>
              <input
                type="text"
                value={form.streetLocality}
                onChange={(e) => setForm({ ...form, streetLocality: e.target.value })}
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("cityTownVillage")} *</span>
              <input
                type="text"
                required
                value={form.cityTownVillage}
                onChange={(e) => setForm({ ...form, cityTownVillage: e.target.value })}
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("district")}</span>
              <input
                type="text"
                value={form.district}
                onChange={(e) => setForm({ ...form, district: e.target.value })}
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("state")} *</span>
              <input
                type="text"
                required
                value={form.state}
                onChange={(e) => setForm({ ...form, state: e.target.value })}
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("pinCode")} *</span>
              <input
                type="text"
                required
                maxLength={6}
                value={form.pinCode}
                onChange={(e) => setForm({ ...form, pinCode: e.target.value.replace(/\D/g, "") })}
                placeholder="411001"
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("country")}</span>
              <input
                type="text"
                value={form.country}
                onChange={(e) => setForm({ ...form, country: e.target.value })}
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>

            <label className="block space-y-1.5 sm:col-span-2 lg:col-span-3">
              <span className="text-xs font-semibold text-[#1E2933]">{tAddr("deliveryInstructions")}</span>
              <textarea
                rows={2}
                value={form.deliveryInstructions}
                onChange={(e) => setForm({ ...form, deliveryInstructions: e.target.value })}
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
              />
            </label>
          </div>

          <label className="inline-flex items-center gap-2.5 text-sm font-medium text-[#1E2933] cursor-pointer">
            <input
              type="checkbox"
              checked={form.isDefault}
              onChange={(e) => setForm({ ...form, isDefault: e.target.checked })}
              className="h-4 w-4 rounded border-[#E5EAE5] text-[#174B35] focus:ring-[#168653]"
            />
            <span>{tAddr("isDefault")}</span>
          </label>

          <div className="flex flex-wrap items-center justify-end gap-3 pt-2 border-t border-[#E5EAE5]">
            <BuyerButton
              variant="secondary"
              type="button"
              onClick={() => {
                setFormOpen(false);
                setEditingId(null);
              }}
            >
              {tActions("cancel")}
            </BuyerButton>
            <BuyerButton type="submit" disabled={saving}>
              {saving ? tActions("saving") : tActions("save")}
            </BuyerButton>
          </div>
        </form>
      )}

      {loading ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {[1, 2].map((idx) => (
            <div
              key={idx}
              className="h-48 animate-pulse rounded-2xl border border-[#E5EAE5] bg-white p-5"
            />
          ))}
        </div>
      ) : addresses.length === 0 ? (
        <BuyerEmptyState
          title={tAddr("noAddresses")}
          description={tAddr("addFirstAddress")}
          action={
            <BuyerButton onClick={openCreateForm}>
              <Plus className="h-4 w-4" />
              {tAddr("addAddress")}
            </BuyerButton>
          }
        />
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {addresses.map((addr) => {
            const line1 = [addr.buildingPremises, addr.streetLocality].filter(Boolean).join(", ");
            const line2 = [addr.cityTownVillage, addr.district, addr.state]
              .filter(Boolean)
              .join(", ");
            const isBusy = busyId === addr.id;

            return (
              <article
                key={addr.id}
                className={`rounded-2xl border bg-white p-5 transition-colors flex flex-col justify-between gap-4 ${
                  addr.isDefault ? "border-[#168653]/45 shadow-[0_6px_20px_-10px_rgba(23,75,53,0.16)]" : "border-[#E5EAE5]"
                }`}
              >
                <div className="space-y-3">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <span className="inline-flex h-8 w-8 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#174B35]">
                        <MapPin className="h-4 w-4" />
                      </span>
                      <div>
                        <h3 className="text-sm font-bold text-[#1E2933]">{addr.label}</h3>
                        <p className="text-xs text-[#64748B]">{addr.country} · {addr.pinCode}</p>
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center gap-1.5">
                      {addr.isDefault && (
                        <BuyerStatusBadge tone="success" label={tAddr("defaultBadge")} />
                      )}
                      {addr.referencedByOrders && (
                        <BuyerStatusBadge tone="info" label={tAddr("referencedByOrders")} />
                      )}
                    </div>
                  </div>

                  <div className="space-y-1 text-sm text-[#1E2933]">
                    {line1 && <p>{line1}</p>}
                    <p>
                      {line2} — <span className="font-semibold">{addr.pinCode}</span>
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-4 text-xs text-[#64748B]">
                    <span className="inline-flex items-center gap-1.5">
                      <User className="h-3.5 w-3.5 text-[#168653]" />
                      {addr.contactPerson}
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <Phone className="h-3.5 w-3.5 text-[#168653]" />
                      {addr.phoneNumber}
                    </span>
                  </div>

                  {addr.deliveryInstructions && (
                    <p className="rounded-xl bg-[#F6F8F5] px-3 py-2 text-xs text-[#64748B]">
                      {addr.deliveryInstructions}
                    </p>
                  )}

                  {addr.referencedByOrders && (
                    <p className="inline-flex items-center gap-1.5 text-[11px] text-amber-700">
                      <ShieldAlert className="h-3.5 w-3.5 shrink-0" />
                      <span>{tAddr("cannotDeleteReferenced")}</span>
                    </p>
                  )}
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-[#E5EAE5] pt-3">
                  <div className="flex items-center gap-2">
                    <BuyerButton
                      variant="secondary"
                      size="sm"
                      onClick={() => openEditForm(addr)}
                      disabled={isBusy}
                    >
                      <Edit3 className="h-3.5 w-3.5" />
                      {tAddr("editAddress")}
                    </BuyerButton>
                    {!addr.isDefault && (
                      <BuyerButton
                        variant="ghost"
                        size="sm"
                        onClick={() => handleSetDefault(addr.id)}
                        disabled={isBusy}
                      >
                        <Star className="h-3.5 w-3.5" />
                        {tAddr("setDefault")}
                      </BuyerButton>
                    )}
                  </div>

                  <BuyerButton
                    variant="ghost"
                    size="sm"
                    onClick={() => handleDelete(addr)}
                    disabled={isBusy || addr.referencedByOrders}
                    title={addr.referencedByOrders ? tAddr("cannotDeleteReferenced") : tAddr("deleteAddress")}
                    className={
                      addr.referencedByOrders
                        ? "text-[#64748B] opacity-45"
                        : "text-rose-600 hover:bg-rose-50 hover:text-rose-700"
                    }
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    {tAddr("deleteAddress")}
                  </BuyerButton>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
}
