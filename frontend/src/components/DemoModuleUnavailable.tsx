"use client";

import Link from "next/link";
import { ArrowLeft, ShieldCheck } from "lucide-react";

interface DemoModuleUnavailableProps {
  portalName: string;
  dashboardHref: string;
  requestedPath: string;
}

export function DemoModuleUnavailable({
  portalName,
  dashboardHref,
  requestedPath,
}: DemoModuleUnavailableProps) {
  return (
    <div className="mx-auto flex max-w-2xl flex-col items-center justify-center px-4 py-16 text-center">
      <div className="w-full rounded-2xl border border-[#D4E6DA] bg-white p-8 shadow-xs space-y-4">
        <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-[#EAF7EF] text-[#168653]">
          <ShieldCheck className="h-6 w-6" />
        </div>
        <div className="space-y-2">
          <p className="text-xs font-bold uppercase tracking-wider text-[#168653]">
            Focused Farmer–Buyer MVP Mode
          </p>
          <h2 className="text-xl font-bold text-[#174B35]">
            Module Hidden for This Demonstration
          </h2>
          <p className="text-sm text-[#475569]">
            The route <span className="font-mono text-xs text-[#174B35]">{requestedPath}</span> belongs to a deferred {portalName} module and is temporarily hidden while demonstrating the core supply, verification, negotiation, order, and delivery workflow.
          </p>
          <p className="text-xs text-[#64748B]">
            Underlying code, APIs, and database tables remain preserved and can be re-enabled via{" "}
            <code className="rounded bg-[#F1F5F9] px-1.5 py-0.5">NEXT_PUBLIC_DEMO_MVP_MODE=false</code>.
          </p>
        </div>
        <div className="pt-2">
          <Link
            href={dashboardHref}
            className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-5 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-[#174B35]"
          >
            <ArrowLeft className="h-4 w-4" />
            Return to {portalName} Dashboard
          </Link>
        </div>
      </div>
    </div>
  );
}
