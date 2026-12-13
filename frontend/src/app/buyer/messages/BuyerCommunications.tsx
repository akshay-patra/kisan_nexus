"use client";

import { useCallback, useEffect, useState } from "react";
import { Archive, Flag, MessageSquare, Paperclip, Send, Ticket } from "lucide-react";
import {
  BuyerErrorState,
  BuyerSectionHeader,
} from "@/components/buyer/BuyerUi";
import {
  archiveBuyerConversation,
  createBuyerTicket,
  getBuyerConversation,
  getBuyerMessageAttachment,
  listBuyerComplaints,
  listBuyerConversations,
  listBuyerTickets,
  replyBuyerTicket,
  reportBuyerMessage,
  sendBuyerMessage,
  startBuyerConversation,
  type BuyerComplaintDto,
  type BuyerConversationDto,
  type BuyerSupportTicketDto,
} from "@/lib/buyerStage9Api";

type View = "messages" | "support";

export default function BuyerCommunications({
  initialView = "messages",
  initialCounterpartyId = "",
  initialSupplyListingId = "",
}: {
  initialView?: View;
  initialCounterpartyId?: string;
  initialSupplyListingId?: string;
}) {
  const [view, setView] = useState<View>(initialView);
  const [conversations, setConversations] = useState<BuyerConversationDto[]>([]);
  const [selected, setSelected] = useState<BuyerConversationDto | null>(null);
  const [tickets, setTickets] = useState<BuyerSupportTicketDto[]>([]);
  const [complaints, setComplaints] = useState<BuyerComplaintDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState("");
  const [attachment, setAttachment] = useState<File | null>(null);
  const [counterpartyId, setCounterpartyId] = useState(initialCounterpartyId);
  const [supplyListingId, setSupplyListingId] = useState(initialSupplyListingId);
  const [subject, setSubject] = useState("");
  const [ticketSubject, setTicketSubject] = useState("");
  const [ticketDescription, setTicketDescription] = useState("");
  const [ticketCategory, setTicketCategory] = useState("GENERAL");
  const [replyText, setReplyText] = useState("");
  const [replyTicketId, setReplyTicketId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [items, ownTickets, ownComplaints] = await Promise.all([
        listBuyerConversations(),
        listBuyerTickets(),
        listBuyerComplaints(),
      ]);
      setConversations(items);
      setTickets(ownTickets);
      setComplaints(ownComplaints);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to load communications.");
    } finally {
      setLoading(false);
    }
  }, []);

  const reload = useCallback(async () => {
    await load();
  }, [load]);

  useEffect(() => {
    let active = true;
    Promise.all([listBuyerConversations(), listBuyerTickets(), listBuyerComplaints()])
      .then(([items, ownTickets, ownComplaints]) => {
        if (!active) return;
        setConversations(items);
        setTickets(ownTickets);
        setComplaints(ownComplaints);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Unable to load communications.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  async function openConversation(id: number) {
    setError(null);
    try {
      setSelected(await getBuyerConversation(id));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to open conversation.");
    }
  }

  async function startConversation(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const id = Number(counterpartyId);
    if (!Number.isSafeInteger(id) || id <= 0) {
      setError("Enter a valid farmer account ID.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const created = await startBuyerConversation({
        counterpartyId: id,
        supplyListingId: Number(supplyListingId) || undefined,
        subject: subject.trim() || undefined,
      });
      setSelected(created);
      setCounterpartyId("");
      setSupplyListingId("");
      setSubject("");
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to start conversation.");
    } finally {
      setBusy(false);
    }
  }

  async function sendMessage(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selected || !message.trim()) return;
    setBusy(true);
    setError(null);
    try {
      await sendBuyerMessage(selected.id, message.trim(), attachment);
      setMessage("");
      setAttachment(null);
      await openConversation(selected.id);
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to send message.");
    } finally {
      setBusy(false);
    }
  }

  async function archiveConversation(id: number) {
    setBusy(true);
    setError(null);
    try {
      await archiveBuyerConversation(id);
      if (selected?.id === id) setSelected(null);
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to archive conversation.");
    } finally {
      setBusy(false);
    }
  }

  async function reportMessage(messageId: number) {
    setError(null);
    try {
      await reportBuyerMessage(messageId, "Reported by buyer for support review");
      if (selected) await openConversation(selected.id);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to report message.");
    }
  }

  async function downloadAttachment(messageId: number, fileName: string | null) {
    setError(null);
    try {
      const { blob } = await getBuyerMessageAttachment(messageId);
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = fileName || "message-attachment";
      anchor.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to download attachment.");
    }
  }

  async function submitTicket(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await createBuyerTicket({
        category: ticketCategory,
        relatedModule: "BUYER_PORTAL",
        subject: ticketSubject.trim(),
        description: ticketDescription.trim(),
      });
      setTicketSubject("");
      setTicketDescription("");
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to create support ticket.");
    } finally {
      setBusy(false);
    }
  }

  async function submitReply(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!replyTicketId || !replyText.trim()) return;
    setBusy(true);
    setError(null);
    try {
      await replyBuyerTicket(replyTicketId, replyText.trim());
      setReplyText("");
      setReplyTicketId(null);
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to reply to support ticket.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="mx-auto max-w-[1440px] space-y-5 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader
        eyebrow="Communication"
        title="Messages and support"
        subtitle="Message suppliers, manage your support requests, and review order complaints."
      />
      {error && <BuyerErrorState message={error} retryLabel="Retry" onRetry={() => void reload()} />}

      <div className="flex gap-2">
        <button type="button" onClick={() => setView("messages")} className={`rounded-xl px-4 py-2 text-sm font-semibold ${view === "messages" ? "bg-[#168653] text-white" : "border border-[#E5EAE5] bg-white text-[#174B35]"}`}>
          <MessageSquare className="mr-2 inline h-4 w-4" />Messages
        </button>
        <button type="button" onClick={() => setView("support")} className={`rounded-xl px-4 py-2 text-sm font-semibold ${view === "support" ? "bg-[#168653] text-white" : "border border-[#E5EAE5] bg-white text-[#174B35]"}`}>
          <Ticket className="mr-2 inline h-4 w-4" />Support and complaints
        </button>
      </div>

      {view === "messages" ? (
        <div className="space-y-4">
          <form onSubmit={(event) => void startConversation(event)} className="grid gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:grid-cols-[1fr_2fr_auto]">
            <label className="sr-only" htmlFor="farmer-id">Farmer account ID</label>
            <input id="farmer-id" type="number" min="1" required value={counterpartyId} onChange={(event) => setCounterpartyId(event.target.value)} placeholder="Farmer account ID" className="h-10 rounded-xl border border-[#E5EAE5] px-3 text-sm" />
            <label className="sr-only" htmlFor="conversation-subject">Subject</label>
            <input id="conversation-subject" value={subject} onChange={(event) => setSubject(event.target.value)} placeholder="Subject (optional)" className="h-10 rounded-xl border border-[#E5EAE5] px-3 text-sm" />
            <button type="submit" disabled={busy} className="rounded-xl bg-[#174B35] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Start conversation</button>
          </form>

          <div className="grid gap-4 lg:grid-cols-[320px_1fr]">
            <section className="space-y-2 rounded-2xl border border-[#E5EAE5] bg-white p-3">
              <h2 className="px-2 py-1 text-sm font-bold text-[#174B35]">Conversations</h2>
              {loading ? <div className="h-24 animate-pulse rounded-xl bg-[#F6F8F5]" /> : conversations.length === 0 ? (
                <p className="p-4 text-center text-sm text-[#64748B]">No conversations yet.</p>
              ) : conversations.map((item) => (
                <button key={item.id} type="button" onClick={() => void openConversation(item.id)} className={`w-full rounded-xl border p-3 text-left ${selected?.id === item.id ? "border-[#168653] bg-[#EAF7EF]" : "border-[#E5EAE5] hover:bg-[#F6F8F5]"}`}>
                  <div className="flex justify-between gap-2"><span className="font-semibold text-[#174B35]">{item.farmerName}</span>{item.unreadCount > 0 && <span className="rounded-full bg-[#168653] px-2 text-xs text-white">{item.unreadCount}</span>}</div>
                  <p className="mt-1 truncate text-xs text-[#64748B]">{item.lastMessagePreview || item.subject || "No messages yet"}</p>
                </button>
              ))}
            </section>

            <section className="flex min-h-[420px] flex-col rounded-2xl border border-[#E5EAE5] bg-white p-4">
              {selected ? (
                <>
                  <header className="flex items-start justify-between gap-3 border-b border-[#E5EAE5] pb-3">
                    <div><h2 className="font-bold text-[#174B35]">{selected.farmerName}</h2><p className="text-xs text-[#64748B]">{selected.subject || selected.conversationReference}</p></div>
                    <button type="button" disabled={busy} onClick={() => void archiveConversation(selected.id)} className="inline-flex items-center gap-1 rounded-lg border px-3 py-2 text-xs text-[#475569] disabled:opacity-50"><Archive className="h-3.5 w-3.5" />Archive</button>
                  </header>
                  <div className="flex-1 space-y-3 overflow-y-auto py-4">
                    {selected.messages.length === 0 ? <p className="text-center text-sm text-[#64748B]">Start the conversation with a message.</p> : selected.messages.map((item) => (
                      <article key={item.id} className="rounded-xl bg-[#F6F8F5] p-3">
                        <div className="flex justify-between gap-2 text-xs"><span className="font-semibold text-[#174B35]">{item.senderName}</span><time className="text-[#64748B]">{new Date(item.createdAt).toLocaleString()}</time></div>
                        <p className="mt-2 whitespace-pre-wrap text-sm text-[#1E2933]">{item.body}</p>
                        {item.hasAttachment && <button type="button" onClick={() => void downloadAttachment(item.id, item.attachmentName)} className="mt-2 inline-flex items-center gap-1 text-xs font-medium text-[#168653]"><Paperclip className="h-3.5 w-3.5" />{item.attachmentName || "Download attachment"}</button>}
                        {!item.reported && item.senderRole !== "BUYER" && <button type="button" onClick={() => void reportMessage(item.id)} className="mt-2 flex items-center gap-1 text-[11px] text-rose-700"><Flag className="h-3 w-3" />Report message</button>}
                      </article>
                    ))}
                  </div>
                  <form onSubmit={(event) => void sendMessage(event)} className="space-y-2 border-t border-[#E5EAE5] pt-3">
                    <label className="sr-only" htmlFor="message-body">Message</label>
                    <textarea id="message-body" required value={message} onChange={(event) => setMessage(event.target.value)} rows={3} maxLength={2000} placeholder="Write a message..." className="w-full rounded-xl border border-[#E5EAE5] p-3 text-sm" />
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <label className="inline-flex cursor-pointer items-center gap-2 text-xs text-[#64748B]"><Paperclip className="h-4 w-4" />Attach image or PDF<input type="file" accept="image/*,application/pdf" onChange={(event) => setAttachment(event.target.files?.[0] ?? null)} className="sr-only" /></label>
                      <button type="submit" disabled={busy || !message.trim()} className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"><Send className="h-4 w-4" />Send</button>
                    </div>
                    {attachment && <p className="text-xs text-[#64748B]">{attachment.name}</p>}
                  </form>
                </>
              ) : <p className="m-auto text-sm text-[#64748B]">Select a conversation to view messages.</p>}
            </section>
          </div>
        </div>
      ) : (
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
          <section className="space-y-4">
            <h2 className="text-lg font-bold text-[#174B35]">Support tickets</h2>
            <form onSubmit={(event) => void submitTicket(event)} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
              <select value={ticketCategory} onChange={(event) => setTicketCategory(event.target.value)} className="h-10 w-full rounded-xl border border-[#E5EAE5] px-3 text-sm">
                <option value="GENERAL">General</option><option value="ORDER">Order</option><option value="ACCOUNT">Account</option><option value="PAYMENT">Payment</option><option value="TECHNICAL">Technical</option>
              </select>
              <input required maxLength={200} value={ticketSubject} onChange={(event) => setTicketSubject(event.target.value)} placeholder="Ticket subject" className="h-10 w-full rounded-xl border border-[#E5EAE5] px-3 text-sm" />
              <textarea required maxLength={2000} rows={4} value={ticketDescription} onChange={(event) => setTicketDescription(event.target.value)} placeholder="Describe the issue" className="w-full rounded-xl border border-[#E5EAE5] p-3 text-sm" />
              <button type="submit" disabled={busy} className="rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Create ticket</button>
            </form>
            {tickets.map((ticket) => (
              <article key={ticket.id} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
                <div className="flex flex-wrap justify-between gap-2"><h3 className="font-semibold text-[#174B35]">{ticket.subject}</h3><span className="text-xs text-[#64748B]">{ticket.ticketReference} · {ticket.status.replaceAll("_", " ")}</span></div>
                <p className="text-sm text-[#475569]">{ticket.description}</p>
                {ticket.resolutionNotes && <p className="rounded-lg bg-[#F6F8F5] p-3 text-xs text-[#475569]">Support update: {ticket.resolutionNotes}</p>}
                <button type="button" onClick={() => setReplyTicketId(replyTicketId === ticket.id ? null : ticket.id)} className="text-xs font-semibold text-[#168653]">Reply</button>
                {replyTicketId === ticket.id && <form onSubmit={(event) => void submitReply(event)} className="flex gap-2"><input maxLength={2000} required value={replyText} onChange={(event) => setReplyText(event.target.value)} placeholder="Reply to this ticket" className="h-10 min-w-0 flex-1 rounded-xl border border-[#E5EAE5] px-3 text-sm" /><button type="submit" disabled={busy} className="rounded-xl bg-[#174B35] px-3 text-sm font-semibold text-white disabled:opacity-50">Send</button></form>}
              </article>
            ))}
            {!loading && tickets.length === 0 && <p className="rounded-xl border border-dashed p-5 text-center text-sm text-[#64748B]">No support tickets.</p>}
          </section>
          <section className="space-y-4">
            <h2 className="text-lg font-bold text-[#174B35]">Order complaints</h2>
            <p className="text-sm text-[#64748B]">These are records linked to your orders; the list does not imply a resolution or investigation outcome.</p>
            {complaints.map((complaint) => (
              <article key={`${complaint.sourceType}-${complaint.sourceId}`} className="space-y-2 rounded-2xl border border-[#E5EAE5] bg-white p-4">
                <div className="flex flex-wrap items-center justify-between gap-2"><h3 className="font-semibold text-[#174B35]">{complaint.subject}</h3><span className="text-xs text-[#64748B]">{complaint.status.replaceAll("_", " ")}</span></div>
                <p className="text-xs text-[#64748B]">{complaint.reference} · Order {complaint.orderNumber} · {complaint.category.replaceAll("_", " ")}</p>
                <p className="text-sm text-[#475569]">{complaint.description}</p>
                {complaint.resolutionNote && <p className="text-xs text-[#64748B]">Resolution note: {complaint.resolutionNote}</p>}
              </article>
            ))}
            {!loading && complaints.length === 0 && <p className="rounded-xl border border-dashed p-5 text-center text-sm text-[#64748B]">No complaints are recorded for your orders.</p>}
          </section>
        </div>
      )}
    </main>
  );
}
