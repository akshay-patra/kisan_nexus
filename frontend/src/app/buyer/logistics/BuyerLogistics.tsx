"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import type { FormEvent } from "react";
import { AlertTriangle, ClipboardCheck, PackageCheck, Truck } from "lucide-react";
import {
  BuyerButton,
  BuyerEmptyState,
  BuyerErrorState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";
import {
  fetchBuyerOrderDetail,
  fetchBuyerOrdersDashboard,
  type OrderDetailDto,
  type OrdersDashboardResponse,
} from "@/lib/buyerPortalApi";
import {
  cancelBuyerPickup,
  getBuyerQualityEvidence,
  getBuyerQuantityEvidence,
  getBuyerOrderIssueEvidence,
  getBuyerReceiptRecords,
  recordBuyerQualityObservation,
  recordBuyerQuantityVerification,
  reportBuyerOrderIssue,
  requestBuyerPickup,
  type BuyerReceiptRecordsDto,
} from "@/lib/buyerStage9Api";
import type {
  OrderIssueCategory,
} from "@/lib/farmerStage7Api";

type OrderQualityInspectionResult = "NO_ISSUE" | "ISSUE_FOUND";

// Commented by agent, reason: Align BuyerLogistics issueCategories with backend OrderIssueCategory enum values
// const issueCategories: OrderIssueCategory[] = [
//   "QUANTITY_SHORTAGE",
//   "QUALITY_ISSUE",
//   "PICKUP_DELAY",
//   "DELIVERY_DELAY",
//   "BUYER_UNAVAILABLE",
//   "DAMAGED_GOODS",
//   "OTHER",
// ];
// End commented by agent
const issueCategories: OrderIssueCategory[] = [
  "MISSING_QUANTITY",
  "DAMAGED_PRODUCE",
  "QUALITY_MISMATCH",
  "PICKUP_DELAY",
  "DELIVERY_DELAY",
  "INCORRECT_PRODUCT",
  "CANCELLATION_REQUEST",
  "OTHER",
];

export default function BuyerLogistics() {
  const [dashboard, setDashboard] = useState<OrdersDashboardResponse | null>(null);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [order, setOrder] = useState<OrderDetailDto | null>(null);
  const [receipt, setReceipt] = useState<BuyerReceiptRecordsDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [pickupDate, setPickupDate] = useState("");
  const [pickupWindow, setPickupWindow] = useState("");
  const [orderItemId, setOrderItemId] = useState("");
  const [received, setReceived] = useState("");
  const [accepted, setAccepted] = useState("");
  const [rejected, setRejected] = useState("");
  const [quantityNotes, setQuantityNotes] = useState("");
  const [quantityEvidence, setQuantityEvidence] = useState<File | null>(null);
  const [qualityResult, setQualityResult] = useState<OrderQualityInspectionResult>("NO_ISSUE");
  const [qualityNotes, setQualityNotes] = useState("");
  const [qualityEvidence, setQualityEvidence] = useState<File | null>(null);
  const [issueCategory, setIssueCategory] = useState<OrderIssueCategory>("OTHER");
  const [issueDescription, setIssueDescription] = useState("");
  const [issueEvidence, setIssueEvidence] = useState<File | null>(null);

  const loadOrders = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setDashboard(await fetchBuyerOrdersDashboard());
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to load orders.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    fetchBuyerOrdersDashboard()
      .then((result) => {
        if (active) setDashboard(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Unable to load orders.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const orders = useMemo(() => dashboard?.orders ?? [], [dashboard]);

  async function selectOrder(id: number) {
    setSelectedId(id);
    setActionError(null);
    try {
      const [detail, records] = await Promise.all([
        fetchBuyerOrderDetail(id),
        getBuyerReceiptRecords(id),
      ]);
      setOrder(detail);
      setReceipt(records);
      setOrderItemId(String(detail.items[0]?.id ?? ""));
    } catch (reason) {
      setOrder(null);
      setReceipt(null);
      setActionError(reason instanceof Error ? reason.message : "Unable to load order logistics.");
    }
  }

  async function refreshSelected() {
    if (selectedId == null) return;
    await selectOrder(selectedId);
    await loadOrders();
  }

  async function submitPickup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!order || !pickupDate || !pickupWindow.trim()) return;
    setBusy(true);
    setActionError(null);
    try {
      const plannedPickupAt = new Date(pickupDate).toISOString();
      const updated = await requestBuyerPickup(order.orderId, {
        plannedPickupAt,
        pickupWindow: pickupWindow.trim(),
      });
      setOrder(updated);
      setPickupDate("");
      setPickupWindow("");
      await loadOrders();
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : "Unable to request pickup.");
    } finally {
      setBusy(false);
    }
  }

  async function cancelPickupRequest() {
    if (!order) return;
    setBusy(true);
    setActionError(null);
    try {
      setOrder(await cancelBuyerPickup(order.orderId));
      await loadOrders();
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : "Unable to cancel pickup request.");
    } finally {
      setBusy(false);
    }
  }

  async function submitQuantity(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!order || !orderItemId || !canRecordReceipt) return;
    setBusy(true);
    setActionError(null);
    try {
      await recordBuyerQuantityVerification(order.orderId, {
        orderItemId: Number(orderItemId),
        receivedQuantity: Number(received),
        acceptedQuantity: Number(accepted),
        rejectedQuantity: Number(rejected),
        notes: quantityNotes.trim() || undefined,
      }, quantityEvidence);
      setReceived("");
      setAccepted("");
      setRejected("");
      setQuantityNotes("");
      setQuantityEvidence(null);
      await refreshSelected();
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : "Unable to record quantity.");
    } finally {
      setBusy(false);
    }
  }

  async function submitQuality(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!order || !orderItemId || !canRecordReceipt) return;
    setBusy(true);
    setActionError(null);
    try {
      await recordBuyerQualityObservation(order.orderId, {
        orderItemId: Number(orderItemId),
        result: qualityResult,
        visualCondition: qualityNotes.trim() || undefined,
      }, qualityEvidence);
      setQualityNotes("");
      setQualityEvidence(null);
      await refreshSelected();
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : "Unable to record quality observation.");
    } finally {
      setBusy(false);
    }
  }

  async function submitIssue(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!order || !issueDescription.trim()) return;
    setBusy(true);
    setActionError(null);
    try {
      await reportBuyerOrderIssue(order.orderId, {
        category: issueCategory,
        description: issueDescription.trim(),
      }, issueEvidence);
      setIssueDescription("");
      setIssueEvidence(null);
      await refreshSelected();
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : "Unable to report issue.");
    } finally {
      setBusy(false);
    }
  }

  async function downloadEvidence(kind: "quantity" | "quality", recordId: number) {
    if (!order) return;
    setActionError(null);
    try {
      const { blob } = kind === "quantity"
        ? await getBuyerQuantityEvidence(order.orderId, recordId)
        : await getBuyerQualityEvidence(order.orderId, recordId);
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = `${kind}-evidence-${recordId}`;
      anchor.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : "Unable to download evidence.");
    }
  }

  async function downloadIssueEvidence(issueId: number) {
    setActionError(null);
    try {
      const { blob } = await getBuyerOrderIssueEvidence(issueId);
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = `order-issue-evidence-${issueId}`;
      anchor.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : "Unable to download issue evidence.");
    }
  }

  const pickupStatus = order?.shipment?.pickupStatus;
  const canCancelPickup = pickupStatus === "REQUESTED" || pickupStatus === "RESCHEDULE_REQUESTED";
  const canRecordReceipt = order != null && [
    "IN_TRANSIT",
    "DELIVERED",
    "COMPLETED",
    "DISPUTED",
    "DELIVERY_FAILED",
  ].includes(order.status);

  return (
    <main className="mx-auto max-w-[1440px] space-y-5 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader
        eyebrow="Orders and logistics"
        title="Delivery coordination"
        subtitle="Manage pickup requests and record receipt observations against your existing orders."
        action={<BuyerButton href="/buyer/orders" variant="secondary" size="sm">All orders</BuyerButton>}
      />
      {error && <BuyerErrorState message={error} retryLabel="Retry" onRetry={() => void loadOrders()} />}
      {actionError && <BuyerErrorState message={actionError} />}

      <div className="grid gap-5 lg:grid-cols-[minmax(280px,0.8fr)_minmax(0,1.8fr)]">
        <section className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
          <h2 className="font-bold text-[#174B35]">Your orders</h2>
          {loading ? <div className="h-28 animate-pulse rounded-xl bg-[#F6F8F5]" /> : orders.length === 0 ? (
            <BuyerEmptyState icon={Truck} title="No orders yet" description="Orders will appear here after they are created through the approved procurement flow." />
          ) : orders.map((item) => (
            <button key={item.orderId} type="button" onClick={() => void selectOrder(item.orderId)} className={`w-full rounded-xl border p-3 text-left ${selectedId === item.orderId ? "border-[#168653] bg-[#EAF7EF]" : "border-[#E5EAE5] hover:bg-[#F6F8F5]"}`}>
              <div className="flex items-center justify-between gap-2"><span className="font-semibold text-[#174B35]">{item.orderNumber}</span><BuyerStatusBadge status={item.status} /></div>
              <p className="mt-1 truncate text-sm text-[#475569]">{item.items.map((row) => row.productName).join(", ")}</p>
              <p className="mt-1 text-xs text-[#64748B]">Placed {new Date(item.placedAt).toLocaleDateString()}</p>
            </button>
          ))}
        </section>

        {!order ? (
          <BuyerEmptyState icon={PackageCheck} title="Select an order" description="Order events, pickup coordination, and buyer-reported receipt records will appear here." />
        ) : (
          <div className="space-y-4">
            <section className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div><h2 className="font-bold text-[#174B35]">{order.orderNumber}</h2><p className="text-sm text-[#64748B]">{order.items.map((item) => `${item.productName} · ${item.quantity} ${item.unit}`).join(" | ")}</p></div>
                <BuyerStatusBadge status={order.status} />
              </div>
              <div className="rounded-xl bg-[#F6F8F5] p-4 text-sm">
                <div className="flex items-center gap-2 font-semibold text-[#174B35]"><Truck className="h-4 w-4" />Order and shipment record</div>
                <p className="mt-2 text-[#475569]">
                  {order.shipment
                    ? `Shipment status: ${order.shipment.shipmentStatus.replaceAll("_", " ")}. Pickup status: ${order.shipment.pickupStatus?.replaceAll("_", " ") ?? "not recorded"}.`
                    : "No shipment record has been created yet."}
                </p>
                <p className="mt-1 text-xs text-[#64748B]">There is no live GPS, carrier route, or delivery-distance integration. This is the recorded order event history only.</p>
                {order.shipment?.events.length ? (
                  <ol className="mt-3 space-y-2 border-l border-[#D3DED4] pl-4">
                    {order.shipment.events.map((event) => <li key={event.id} className="text-xs text-[#475569]"><span className="font-semibold">{event.eventType.replaceAll("_", " ")}</span> · {new Date(event.eventTime).toLocaleString()}</li>)}
                  </ol>
                ) : null}
                {order.timeline.length > 0 && <p className="mt-3 text-xs text-[#64748B]">Order status changes: {order.timeline.map((event) => event.newStatus.replaceAll("_", " ")).join(" → ")}</p>}
              </div>
            </section>

            <section className="grid gap-4 xl:grid-cols-2">
              <form onSubmit={(event) => void submitPickup(event)} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
                <h3 className="font-semibold text-[#174B35]">Request a pickup window</h3>
                <p className="text-xs text-[#64748B]">This submits a request to the supplier. It does not confirm transport or create a carrier booking.</p>
                <input type="datetime-local" required value={pickupDate} onChange={(event) => setPickupDate(event.target.value)} className="h-10 w-full rounded-xl border border-[#E5EAE5] px-3 text-sm" />
                <input required maxLength={120} value={pickupWindow} onChange={(event) => setPickupWindow(event.target.value)} placeholder="Pickup window (for example, 9 AM–12 PM)" className="h-10 w-full rounded-xl border border-[#E5EAE5] px-3 text-sm" />
                <div className="flex gap-2">
                  <button type="submit" disabled={busy} className="rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Request pickup</button>
                  {canCancelPickup && <button type="button" disabled={busy} onClick={() => void cancelPickupRequest()} className="rounded-xl border border-[#E5EAE5] px-4 py-2 text-sm font-semibold text-[#475569] disabled:opacity-50">Cancel request</button>}
                </div>
              </form>

              <form onSubmit={(event) => void submitQuantity(event)} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
                <div className="flex items-center gap-2"><ClipboardCheck className="h-4 w-4 text-[#168653]" /><h3 className="font-semibold text-[#174B35]">Record received quantity</h3></div>
                <p className="text-xs text-[#64748B]">Buyer-reported quantity record, kept per order item and unit. This is not an independent inspection.</p>
                {!canRecordReceipt && <p className="text-xs text-amber-700">Receipt records are available after dispatch.</p>}
                <ItemSelect items={order.items} value={orderItemId} onChange={setOrderItemId} />
                <div className="grid grid-cols-3 gap-2">
                  <NumberInput label="Received" value={received} onChange={setReceived} />
                  <NumberInput label="Accepted" value={accepted} onChange={setAccepted} />
                  <NumberInput label="Rejected" value={rejected} onChange={setRejected} />
                </div>
                <input value={quantityNotes} onChange={(event) => setQuantityNotes(event.target.value)} maxLength={1000} placeholder="Notes (optional)" className="h-10 w-full rounded-xl border border-[#E5EAE5] px-3 text-sm" />
                <FilePicker label="Evidence image" file={quantityEvidence} onChange={setQuantityEvidence} accept="image/*" />
                <button type="submit" disabled={busy || !canRecordReceipt || !orderItemId || received === "" || accepted === "" || rejected === ""} className="rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Save quantity record</button>
              </form>

              <form onSubmit={(event) => void submitQuality(event)} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
                <div className="flex items-center gap-2"><ClipboardCheck className="h-4 w-4 text-[#168653]" /><h3 className="font-semibold text-[#174B35]">Add a quality observation</h3></div>
                <p className="text-xs text-[#64748B]">This records your own observation. It is not a third-party or authorized physical inspection.</p>
                {!canRecordReceipt && <p className="text-xs text-amber-700">Receipt observations are available after dispatch.</p>}
                <ItemSelect items={order.items} value={orderItemId} onChange={setOrderItemId} />
                <select value={qualityResult} onChange={(event) => setQualityResult(event.target.value as OrderQualityInspectionResult)} className="h-10 w-full rounded-xl border border-[#E5EAE5] px-3 text-sm"><option value="NO_ISSUE">No issue observed</option><option value="ISSUE_FOUND">Issue observed</option></select>
                <textarea rows={2} maxLength={1000} value={qualityNotes} onChange={(event) => setQualityNotes(event.target.value)} placeholder="Condition, packaging or other observation" className="w-full rounded-xl border border-[#E5EAE5] p-3 text-sm" />
                <FilePicker label="Evidence image" file={qualityEvidence} onChange={setQualityEvidence} accept="image/*" />
                <button type="submit" disabled={busy || !canRecordReceipt || !orderItemId} className="rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Save observation</button>
              </form>

              <form onSubmit={(event) => void submitIssue(event)} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
                <div className="flex items-center gap-2"><AlertTriangle className="h-4 w-4 text-amber-600" /><h3 className="font-semibold text-[#174B35]">Report an order issue</h3></div>
                <select value={issueCategory} onChange={(event) => setIssueCategory(event.target.value as OrderIssueCategory)} className="h-10 w-full rounded-xl border border-[#E5EAE5] px-3 text-sm">{issueCategories.map((category) => <option key={category} value={category}>{category.replaceAll("_", " ")}</option>)}</select>
                <textarea required maxLength={1500} rows={3} value={issueDescription} onChange={(event) => setIssueDescription(event.target.value)} placeholder="Describe the issue" className="w-full rounded-xl border border-[#E5EAE5] p-3 text-sm" />
                <FilePicker label="Evidence image" file={issueEvidence} onChange={setIssueEvidence} accept="image/*" />
                <button type="submit" disabled={busy || !issueDescription.trim()} className="rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Submit issue</button>
              </form>
            </section>

            <section className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
              <h3 className="font-semibold text-[#174B35]">Receipt records</h3>
              {!receipt || (receipt.quantityVerifications.length === 0 && receipt.qualityInspections.length === 0) ? (
                <p className="text-sm text-[#64748B]">No buyer receipt records have been submitted for this order.</p>
              ) : (
                <div className="space-y-2">
                  {receipt.quantityVerifications.map((record) => <div key={`q-${record.id}`} className="rounded-lg bg-[#F6F8F5] p-3 text-xs text-[#475569]"><strong>{record.productName}</strong>: {record.receivedQuantity} {record.unit} received; {record.acceptedQuantity} accepted, {record.rejectedQuantity} rejected. Source: {record.source.replaceAll("_", " ")}{record.hasEvidence && <button type="button" onClick={() => void downloadEvidence("quantity", record.id)} className="ml-2 font-semibold text-[#168653] underline">Download evidence</button>}</div>)}
                  {receipt.qualityInspections.map((record) => <div key={`i-${record.id}`} className="rounded-lg bg-[#F6F8F5] p-3 text-xs text-[#475569]"><strong>{record.productName}</strong>: buyer observation — {record.result === "ISSUE_FOUND" ? "issue reported" : "no issue reported"}. Source: {record.source.replaceAll("_", " ")}{record.hasEvidence && <button type="button" onClick={() => void downloadEvidence("quality", record.id)} className="ml-2 font-semibold text-[#168653] underline">Download evidence</button>}</div>)}
                </div>
              )}
              {order.issues.length > 0 && <div className="border-t border-[#E5EAE5] pt-3"><h4 className="text-sm font-semibold text-[#174B35]">Reported issues</h4>              {order.issues.map((issue) => <div key={issue.id} className="mt-2 text-xs text-[#475569]">{issue.category.replaceAll("_", " ")} · {issue.status.replaceAll("_", " ")} — {issue.description}{issue.hasEvidence && <button type="button" onClick={() => void downloadIssueEvidence(issue.id)} className="ml-2 font-semibold text-[#168653] underline">Download evidence</button>}</div>)}</div>}
            </section>
          </div>
        )}
      </div>
    </main>
  );
}

function ItemSelect({ items, value, onChange }: { items: OrderDetailDto["items"]; value: string; onChange: (value: string) => void }) {
  return <select required value={value} onChange={(event) => onChange(event.target.value)} className="h-10 w-full rounded-xl border border-[#E5EAE5] px-3 text-sm">
    {items.map((item) => <option key={item.id} value={item.id}>{item.productName} · {item.quantity} {item.unit}</option>)}
  </select>;
}

function NumberInput({ label, value, onChange }: { label: string; value: string; onChange: (value: string) => void }) {
  return <label className="text-[11px] text-[#64748B]">{label}<input required type="number" min="0" step="0.001" value={value} onChange={(event) => onChange(event.target.value)} className="mt-1 h-10 w-full rounded-lg border border-[#E5EAE5] px-2 text-sm text-[#1E2933]" /></label>;
}

function FilePicker({ label, file, onChange, accept }: { label: string; file: File | null; onChange: (file: File | null) => void; accept: string }) {
  return <label className="flex cursor-pointer flex-wrap items-center gap-2 text-xs text-[#64748B]">{label}<input type="file" accept={accept} onChange={(event) => onChange(event.target.files?.[0] ?? null)} className="max-w-full text-xs" />{file && <span>{file.name}</span>}</label>;
}
