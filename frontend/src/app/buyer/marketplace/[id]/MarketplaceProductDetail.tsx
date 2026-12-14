"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { ArrowLeft, Bookmark, Check, MapPin, ShieldCheck } from "lucide-react";
import { formatInr } from "@/components/farmer/FinanceUi";
import { BuyerSupplyThumbnail } from "@/components/buyer/BuyerCharts";
import {
  BuyerButton,
  BuyerErrorState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  fetchMarketplaceSupply,
  saveMarketplaceSupply,
  type MarketplaceSupplyDto,
} from "@/lib/buyerPortalApi";
import { isBuyerRouteVisible } from "@/lib/mvpVisibility";

export default function MarketplaceProductDetail({ listingId }: { listingId: string }) {
  const { formatDate, translateCategory, translateProduce, translateQuality } = useI18n();
  const tStage7 = useTranslations("buyer.portal.stage7");
  const [item, setItem] = useState<MarketplaceSupplyDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(async () => {
    const id = Number(listingId);
    if (!Number.isSafeInteger(id) || id <= 0) {
      setError("Invalid listing identifier.");
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      setItem(await fetchMarketplaceSupply(id));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load this listing.");
    } finally {
      setLoading(false);
    }
  }, [listingId]);

  useEffect(() => { void Promise.resolve().then(() => load()); }, [load]);

  const handleSave = async () => {
    if (!item || saved) return;
    setFeedback(null);
    try {
      await saveMarketplaceSupply(item.id);
      setSaved(true);
      setFeedback("Product saved to your account.");
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : "Unable to save product.");
    }
  };

  if (loading) {
    return <div className="mx-auto max-w-5xl animate-pulse space-y-4 p-6"><div className="h-8 w-1/3 rounded bg-[#E5EAE5]" /><div className="h-80 rounded-2xl bg-[#E5EAE5]" /></div>;
  }
  if (error || !item) {
    return <div className="mx-auto max-w-5xl p-6"><BuyerErrorState message={error ?? "Listing unavailable."} retryLabel="Retry" onRetry={() => void load()} /></div>;
  }

  const canMessageSupplier = isBuyerRouteVisible("/buyer/messages");
  // Commented by agent, reason: Hide contextual Message supplier CTA when /buyer/messages is disabled under DEMO_MVP_MODE
  // <BuyerButton href={`/buyer/messages?...`} variant="secondary" size="sm" className="mt-2 w-full">Message supplier</BuyerButton>
  // End commented by agent

  return (
    <div className="mx-auto max-w-6xl space-y-5 p-4 sm:p-6 lg:p-8">
      <Link href="/buyer/marketplace" className="inline-flex items-center gap-2 text-sm font-semibold text-[#168653] hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to marketplace
      </Link>
      <div className="grid gap-5 lg:grid-cols-[1.3fr_1fr]">
        <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <BuyerSupplyThumbnail
            imageUrl={item.hasImage ? `/api/marketplace/supply/${item.id}/image` : null}
            alt={item.productName}
          />
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <p className="text-xs font-bold uppercase tracking-wide text-[#168653]">{translateCategory(item.category ?? "Other")}</p>
              <h1 className="mt-1 text-2xl font-bold text-[#174B35]">
                {translateProduce(item.productName)}{item.variety ? ` · ${item.variety}` : ""}
              </h1>
            </div>
            <BuyerStatusBadge status={item.status} label="Available" />
          </div>
          {item.description && <p className="text-sm leading-6 text-[#475569]">{item.description}</p>}
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="rounded-xl bg-[#F6F8F5] p-3"><p className="text-xs text-[#64748B]">Available quantity</p><p className="mt-1 font-bold">{item.availableQuantity} {item.unit}</p></div>
            <div className="rounded-xl bg-[#F6F8F5] p-3"><p className="text-xs text-[#64748B]">Asking price</p><p className="mt-1 font-bold text-[#168653]">{formatInr(item.askingPricePerUnit)} / {item.unit}</p></div>
            <div className="rounded-xl bg-[#F6F8F5] p-3"><p className="text-xs text-[#64748B]">Harvest date</p><p className="mt-1 font-bold">{item.harvestDate ? formatDate(item.harvestDate) : "Not recorded"}</p></div>
            <div className="rounded-xl bg-[#F6F8F5] p-3"><p className="text-xs text-[#64748B]">Available from</p><p className="mt-1 font-bold">{formatDate(item.availableFrom)}</p></div>
          </div>
          <div className="space-y-1 text-sm text-[#475569]">
            <p><span className="font-semibold">Quality:</span> {translateQuality(item.quality)}</p>
            <p><span className="font-semibold">Packaging:</span> {item.packagingDetails ?? "Not specified"}</p>
            <p><span className="font-semibold">Minimum order:</span> Not specified in this listing</p>
          </div>
        </section>

        <aside className="space-y-5">
          <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
            <BuyerSectionHeader title="Supplier" subtitle="Public supplier information" />
            <p className="mt-4 text-lg font-bold text-[#174B35]">{item.supplierName}</p>
            <p className="mt-1 text-sm text-[#64748B]">Farmer · {item.supplierVerificationStatus.replaceAll("_", " ")}</p>
            {item.approximateLocation && <p className="mt-2 flex items-center gap-1 text-sm text-[#64748B]"><MapPin className="h-4 w-4 text-[#168653]" />{item.approximateLocation}</p>}
            <BuyerButton
              href={`/buyer/marketplace?${new URLSearchParams({ supplierId: String(item.supplierId) }).toString()}`}
              variant="secondary"
              size="sm"
              className="mt-4 w-full"
            >
              View supplier listings
            </BuyerButton>
            {canMessageSupplier && (
              <BuyerButton
                href={`/buyer/messages?${new URLSearchParams({ farmerId: String(item.supplierId), listingId: String(item.id) }).toString()}`}
                variant="secondary"
                size="sm"
                className="mt-2 w-full"
              >
                Message supplier
              </BuyerButton>
            )}
          </section>

          <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
            <BuyerSectionHeader title="Harvest evidence" subtitle="Each indicator reflects a separate recorded status." />
            <ul className="mt-4 space-y-3 text-sm">
              <EvidenceRow label="Farmer account verification" active={item.farmerAccountVerified} />
              <EvidenceRow label="In-app capture evidence recorded" active={item.captureEvidenceRecorded} />
              <EvidenceRow label="Location evidence recorded" active={item.locationEvidenceRecorded} />
              <EvidenceRow label="Quality physically inspected" active={item.physicallyInspected} />
              <EvidenceRow label="Listing evidence review" active={item.evidenceStatus === "EVIDENCE_ACCEPTED"} />
            </ul>
            <p className="mt-4 rounded-xl bg-amber-50 p-3 text-xs leading-5 text-amber-900">
              Location or image evidence alone does not establish crop authenticity. No precise farm coordinates are displayed.
            </p>
          </section>
          <section className="space-y-2 rounded-2xl border border-[#E5EAE5] bg-white p-5">
            <BuyerButton variant="primary" size="md" className="w-full" onClick={() => void handleSave()} disabled={saved}>
              {saved ? <Check className="h-4 w-4" /> : <Bookmark className="h-4 w-4" />}
              {saved ? "Saved" : "Save product"}
            </BuyerButton>
            <BuyerButton href={`/buyer/requirements/create?productId=${item.productId}`} variant="secondary" size="md" className="w-full">
              Create purchase requirement
            </BuyerButton>
            <BuyerButton href={`/buyer/offers/create?listingId=${item.id}`} variant="secondary" size="md" className="w-full">
              {tStage7("makeOffer")}
            </BuyerButton>
            {feedback && <p role="status" className="pt-1 text-xs text-[#174B35]">{feedback}</p>}
            <p className="text-center text-[11px] text-[#64748B]">{tStage7("offerOrderNotice")}</p>
          </section>
        </aside>
      </div>
    </div>
  );
}

function EvidenceRow({ label, active }: { label: string; active: boolean }) {
  return (
    <li className="flex items-center justify-between gap-3">
      <span className="flex items-center gap-2 text-[#334155]">
        <ShieldCheck className={`h-4 w-4 ${active ? "text-[#168653]" : "text-[#94A3B8]"}`} />
        {label}
      </span>
      <BuyerStatusBadge status={active ? "RECORDED" : "NOT_RECORDED"} label={active ? "Recorded" : "Not recorded"} />
    </li>
  );
}
