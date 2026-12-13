"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { Archive, Download, Flag, MessageSquare, Paperclip, RefreshCw, Send } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { createIdempotencyKey } from "@/lib/api/apiClient";
import {
  archiveFarmerConversation,
  downloadFarmerMessageAttachment,
  getFarmerConversation,
  listFarmerConversations,
  reportConversationMessage,
  sendFarmerMessage,
  startFarmerConversation,
  type ConversationDto,
} from "@/lib/farmerStage9Api";
import { formatDateTime } from "@/components/farmer/FinanceUi";

export default function MessagesModule() {
  const t = useTranslations();
  const [conversations, setConversations] = useState<ConversationDto[]>([]);
  const [selected, setSelected] = useState<ConversationDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [messageText, setMessageText] = useState("");
  const [attachment, setAttachment] = useState<File | null>(null);
  const [buyerId, setBuyerId] = useState("");
  const [subject, setSubject] = useState("");
  const pendingMsgKeyRef = useRef<string | null>(null);

  const loadList = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setConversations(await listFarmerConversations(false));
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  const openConv = useCallback(async (id: number) => {
    try {
      const detail = await getFarmerConversation(id);
      setSelected(detail);
      setConversations((prev) => prev.map((c) => (c.id === id ? { ...c, unreadCount: 0 } : c)));
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    }
  }, [t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await loadList();
    });
    return () => {
      cancelled = true;
    };
  }, [loadList]);

  async function handleStart(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      const created = await startFarmerConversation({
        counterpartyId: Number(buyerId),
        subject: subject.trim() || undefined,
      });
      setBuyerId("");
      setSubject("");
      setSelected(created);
      await loadList();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    }
  }

  async function handleSend(e: React.FormEvent) {
    e.preventDefault();
    if (!selected || !messageText.trim()) return;
    setSending(true);
    setError(null);
    if (!pendingMsgKeyRef.current) {
      pendingMsgKeyRef.current = createIdempotencyKey("msg");
    }
    try {
      await sendFarmerMessage(
        selected.id,
        messageText.trim(),
        attachment,
        pendingMsgKeyRef.current
      );
      pendingMsgKeyRef.current = null;
      setMessageText("");
      setAttachment(null);
      await openConv(selected.id);
      await loadList();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    } finally {
      setSending(false);
    }
  }

  async function handleArchive(id: number) {
    await archiveFarmerConversation(id);
    if (selected?.id === id) setSelected(null);
    await loadList();
  }

  async function handleReport(msgId: number) {
    await reportConversationMessage(msgId, "Inappropriate message reported by farmer");
    if (selected) await openConv(selected.id);
  }

  async function handleDownloadMessageAttachment(msgId: number, attachmentName?: string | null) {
    setError(null);
    try {
      await downloadFarmerMessageAttachment(msgId, attachmentName);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage9.messages.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage9.messages.subtitle")}</p>
        </div>
        <button
          type="button"
          onClick={() => void loadList()}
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

      <form onSubmit={(e) => void handleStart(e)} className="grid grid-cols-1 gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:grid-cols-3">
        <input
          type="number"
          required
          placeholder={t("farmer.stage9.messages.buyerIdPlaceholder")}
          value={buyerId}
          onChange={(e) => setBuyerId(e.target.value)}
          className="rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
        />
        <input
          type="text"
          placeholder={t("farmer.stage9.messages.subjectPlaceholder")}
          value={subject}
          onChange={(e) => setSubject(e.target.value)}
          className="rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
        />
        <button
          type="submit"
          className="rounded-xl bg-[#174B35] px-4 py-2 text-sm font-semibold text-white hover:bg-[#168653]"
        >
          {t("farmer.stage9.messages.startNew")}
        </button>
      </form>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-4 space-y-2">
          <h2 className="text-sm font-bold text-[#174B35]">{t("farmer.stage9.messages.inbox")}</h2>
          {conversations.length === 0 ? (
            <p className="py-6 text-center text-xs text-[#64748B]">{t("farmer.stage9.messages.empty")}</p>
          ) : (
            conversations.map((c) => (
              <button
                key={c.id}
                type="button"
                onClick={() => void openConv(c.id)}
                className={`w-full rounded-xl border p-3 text-left transition ${
                  selected?.id === c.id ? "border-[#168653] bg-[#EAF7EF]/60" : "border-[#E5EAE5] hover:bg-[#F6F8F5]"
                }`}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-bold text-[#1E2933]">{c.buyerName}</span>
                  {c.unreadCount > 0 && (
                    <span className="rounded-full bg-[#168653] px-2 py-0.5 text-[10px] font-bold text-white">
                      {c.unreadCount}
                    </span>
                  )}
                </div>
                {c.lastMessagePreview && (
                  <p className="mt-1 truncate text-xs text-[#64748B]">{c.lastMessagePreview}</p>
                )}
              </button>
            ))
          )}
        </div>

        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 lg:col-span-2 flex flex-col justify-between min-h-105">
          {!selected ? (
            <div className="m-auto text-center">
              <MessageSquare className="mx-auto h-10 w-10 text-[#168653]/50" />
              <p className="mt-2 text-sm text-[#64748B]">{t("farmer.stage9.messages.selectPrompt")}</p>
            </div>
          ) : (
            <>
              <div className="flex items-center justify-between border-b border-[#E5EAE5] pb-3">
                <div>
                  <h2 className="text-base font-bold text-[#174B35]">{selected.buyerName}</h2>
                  <p className="text-xs text-[#64748B]">{selected.subject ?? selected.conversationReference}</p>
                </div>
                <button
                  type="button"
                  onClick={() => void handleArchive(selected.id)}
                  className="inline-flex items-center gap-1 rounded-xl border border-[#E5EAE5] px-3 py-1.5 text-xs text-[#64748B]"
                >
                  <Archive className="h-3.5 w-3.5" />
                  {t("farmer.stage9.messages.archive")}
                </button>
              </div>

              <div className="my-4 flex-1 space-y-3 overflow-y-auto max-h-85">
                {selected.messages.map((m) => (
                  <div
                    key={m.id}
                    className={`rounded-xl p-3 text-sm ${
                      m.senderRole === "FARMER" ? "ml-8 bg-[#EAF7EF]" : "mr-8 bg-[#F6F8F5]"
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2 text-xs text-[#64748B]">
                      <span className="font-semibold text-[#1E2933]">{m.senderName} ({m.senderRole})</span>
                      <span>{formatDateTime(m.createdAt)}</span>
                    </div>
                    <p className="mt-1 text-[#1E2933]">{m.body}</p>
                    {m.hasAttachment && (
                      <button
                        type="button"
                        onClick={() => void handleDownloadMessageAttachment(m.id, m.attachmentName)}
                        className="mt-1 inline-flex items-center gap-1 text-xs font-semibold text-[#168653] hover:underline"
                      >
                        <Paperclip className="h-3 w-3" />
                        <Download className="h-3 w-3" />
                        {m.attachmentName || `attachment-${m.id}`}
                      </button>
                    )}
                    {m.senderRole !== "FARMER" && !m.reported && (
                      <button
                        type="button"
                        onClick={() => void handleReport(m.id)}
                        className="mt-1 inline-flex items-center gap-1 text-[11px] text-rose-600 hover:underline"
                      >
                        <Flag className="h-3 w-3" /> {t("farmer.stage9.messages.report")}
                      </button>
                    )}
                  </div>
                ))}
              </div>

              <form onSubmit={(e) => void handleSend(e)} className="flex flex-wrap items-center gap-2 border-t border-[#E5EAE5] pt-3">
                <input
                  type="text"
                  required
                  value={messageText}
                  onChange={(e) => setMessageText(e.target.value)}
                  placeholder={t("farmer.stage9.messages.typePlaceholder")}
                  className="min-w-50 flex-1 rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
                />
                <input
                  type="file"
                  accept="image/*,.pdf"
                  onChange={(e) => setAttachment(e.target.files?.[0] ?? null)}
                  className="text-xs text-[#64748B] max-w-45"
                />
                <button
                  type="submit"
                  disabled={sending}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35] disabled:opacity-60"
                >
                  <Send className="h-4 w-4" />
                  {t("farmer.stage9.messages.send")}
                </button>
              </form>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
