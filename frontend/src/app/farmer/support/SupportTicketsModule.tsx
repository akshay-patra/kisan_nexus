"use client";

import React, { useCallback, useEffect, useState } from "react";
import { Download, HelpCircle, Paperclip, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  createFarmerTicket,
  downloadFarmerTicketAttachment,
  listFarmerTickets,
  replyFarmerTicket,
  type SupportTicketDto,
} from "@/lib/farmerStage9Api";
import { FinanceStatusBadge, formatDateTime } from "@/components/farmer/FinanceUi";

export default function SupportTicketsModule() {
  const t = useTranslations();
  const [tickets, setTickets] = useState<SupportTicketDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [category, setCategory] = useState("ORDER");
  const [subject, setSubject] = useState("");
  const [description, setDescription] = useState("");
  const [orderId, setOrderId] = useState("");
  const [replyMap, setReplyMap] = useState<Record<number, string>>({});
  const [replyFileMap, setReplyFileMap] = useState<Record<number, File | null>>({});

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setTickets(await listFarmerTickets());
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await load();
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await createFarmerTicket({
        category,
        subject: subject.trim(),
        description: description.trim(),
        relatedOrderId: orderId ? Number(orderId) : undefined,
      });
      setSubject("");
      setDescription("");
      setOrderId("");
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleReply(ticketId: number) {
    const msg = (replyMap[ticketId] ?? "").trim();
    if (!msg) return;
    setError(null);
    try {
      await replyFarmerTicket(ticketId, msg, replyFileMap[ticketId] ?? null);
      setReplyMap((prev) => ({ ...prev, [ticketId]: "" }));
      setReplyFileMap((prev) => ({ ...prev, [ticketId]: null }));
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    }
  }

  async function handleDownloadTicketAttachment(messageId: number, attachmentName?: string | null) {
    setError(null);
    try {
      await downloadFarmerTicketAttachment(messageId, attachmentName);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage9.support.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage9.support.subtitle")}</p>
        </div>
        <button
          type="button"
          onClick={() => void load()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          {t("farmer.stage9.common.refresh")}
        </button>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <form onSubmit={(e) => void handleCreate(e)} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3 h-fit">
          <h2 className="text-base font-bold text-[#174B35]">{t("farmer.stage9.support.raiseTitle")}</h2>
          <select
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          >
            <option value="ACCOUNT">ACCOUNT</option>
            <option value="SUPPLY">SUPPLY</option>
            <option value="HARVEST_VERIFICATION">HARVEST_VERIFICATION</option>
            <option value="BUYER_COMMUNICATION">BUYER_COMMUNICATION</option>
            <option value="ORDER">ORDER</option>
            <option value="DELIVERY">DELIVERY</option>
            <option value="PAYMENT">PAYMENT</option>
            <option value="SETTLEMENT">SETTLEMENT</option>
            <option value="TECHNICAL">TECHNICAL</option>
          </select>
          <input
            type="text"
            required
            placeholder={t("farmer.stage9.support.subject")}
            value={subject}
            onChange={(e) => setSubject(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <textarea
            rows={3}
            required
            placeholder={t("farmer.stage9.support.description")}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="number"
            placeholder={t("farmer.stage9.support.orderId")}
            value={orderId}
            onChange={(e) => setOrderId(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-xl bg-[#174B35] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#168653] disabled:opacity-60"
          >
            {t("farmer.stage9.common.submit")}
          </button>
        </form>

        <div className="space-y-4 lg:col-span-2">
          {tickets.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
              <HelpCircle className="mx-auto h-10 w-10 text-[#168653]/60" />
              <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage9.support.empty")}</p>
            </div>
          ) : (
            tickets.map((tkt) => (
              <div key={tkt.id} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="font-mono text-xs font-bold text-[#174B35]">{tkt.ticketReference}</span>
                  <FinanceStatusBadge status={tkt.status} />
                </div>
                <h3 className="text-base font-bold text-[#1E2933]">{tkt.subject}</h3>
                <p className="text-sm text-[#64748B]">{tkt.description}</p>
                {tkt.messages.length > 0 && (
                  <div className="space-y-2 border-t border-[#F0F4F0] pt-3">
                    {tkt.messages.map((m) => (
                      <div key={m.id} className="rounded-xl bg-[#F6F8F5] p-2.5 text-xs">
                        <div className="flex justify-between text-[#64748B]">
                          <span className="font-semibold text-[#1E2933]">{m.senderName} ({m.senderRole})</span>
                          <span>{formatDateTime(m.createdAt)}</span>
                        </div>
                        <p className="mt-1 text-[#1E2933]">{m.message}</p>
                        {m.hasAttachment && (
                          <button
                            type="button"
                            onClick={() => void handleDownloadTicketAttachment(m.id, m.attachmentName)}
                            className="mt-1 inline-flex items-center gap-1 text-xs font-semibold text-[#168653] hover:underline"
                          >
                            <Paperclip className="h-3 w-3" />
                            <Download className="h-3 w-3" />
                            {m.attachmentName || `ticket-attachment-${m.id}`}
                          </button>
                        )}
                      </div>
                    ))}
                  </div>
                )}
                <div className="flex flex-wrap items-center gap-2 pt-1">
                  <input
                    type="text"
                    value={replyMap[tkt.id] ?? ""}
                    onChange={(e) => setReplyMap((prev) => ({ ...prev, [tkt.id]: e.target.value }))}
                    placeholder={t("farmer.stage9.support.replyPlaceholder")}
                    className="min-w-45 flex-1 rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-1.5 text-sm"
                  />
                  <input
                    type="file"
                    accept="image/*,.pdf"
                    onChange={(e) =>
                      setReplyFileMap((prev) => ({ ...prev, [tkt.id]: e.target.files?.[0] ?? null }))
                    }
                    className="max-w-44 text-xs text-[#64748B]"
                  />
                  <button
                    type="button"
                    onClick={() => void handleReply(tkt.id)}
                    className="rounded-xl bg-[#168653] px-3.5 py-1.5 text-xs font-semibold text-white"
                  >
                    {t("farmer.stage9.support.replyBtn")}
                  </button>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
