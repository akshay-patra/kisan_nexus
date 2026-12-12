"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Lightbulb, Search, ThumbsDown, ThumbsUp } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { listFaqs, sendFaqFeedback, type FaqDto } from "@/lib/farmerStage9Api";

export default function HelpCenterModule() {
  const t = useTranslations();
  const [faqs, setFaqs] = useState<FaqDto[]>([]);
  const [query, setQuery] = useState("");
  const [loading, setLoading] = useState(true);

  const load = useCallback(async (q: string) => {
    setLoading(true);
    try {
      setFaqs(await listFaqs(q || undefined));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await load("");
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  async function handleVote(id: number, helpful: boolean) {
    const updated = await sendFaqFeedback(id, helpful);
    setFaqs((prev) => prev.map((f) => (f.id === updated.id ? updated : f)));
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage9.help.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage9.help.subtitle")}</p>
        </div>
        <Link
          href="/farmer/support"
          className="rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
        >
          {t("farmer.stage9.help.needMoreHelp")}
        </Link>
      </div>

      <div className="relative">
        <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
        <input
          type="text"
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            void load(e.target.value);
          }}
          placeholder={t("farmer.stage9.help.searchPlaceholder")}
          className="w-full rounded-xl border border-[#D4E6DA] bg-white py-2.5 pl-9 pr-3 text-sm"
        />
      </div>

      {loading && faqs.length === 0 ? (
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-8 text-center text-sm text-[#64748B]">
          {t("farmer.stage9.common.loading")}
        </div>
      ) : faqs.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <Lightbulb className="mx-auto h-10 w-10 text-[#168653]/60" />
          <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage9.help.empty")}</p>
        </div>
      ) : (
        <div className="space-y-3">
          {faqs.map((faq) => (
            <div key={faq.id} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-2">
              <span className="rounded-full bg-[#EAF7EF] px-2.5 py-0.5 text-xs font-semibold text-[#168653]">
                {faq.category}
              </span>
              <h2 className="text-base font-bold text-[#174B35]">{faq.question}</h2>
              <p className="text-sm text-[#1E2933]">{faq.answer}</p>
              <div className="flex items-center gap-3 pt-2 text-xs text-[#64748B]">
                <button
                  type="button"
                  onClick={() => void handleVote(faq.id, true)}
                  className="inline-flex items-center gap-1 rounded-lg border border-[#E5EAE5] px-2.5 py-1 hover:bg-[#EAF7EF]"
                >
                  <ThumbsUp className="h-3.5 w-3.5 text-[#168653]" />
                  {t("farmer.stage9.help.helpful")} ({faq.helpfulCount})
                </button>
                <button
                  type="button"
                  onClick={() => void handleVote(faq.id, false)}
                  className="inline-flex items-center gap-1 rounded-lg border border-[#E5EAE5] px-2.5 py-1 hover:bg-rose-50"
                >
                  <ThumbsDown className="h-3.5 w-3.5" />
                  {t("farmer.stage9.help.notHelpful")} ({faq.notHelpfulCount})
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
