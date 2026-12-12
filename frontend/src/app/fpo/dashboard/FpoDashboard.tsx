"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Building2, Handshake, Layers3, RefreshCw, Users } from "lucide-react";
import { apiClient } from "@/lib/api/apiClient";
import { FinanceStatusBadge } from "@/components/farmer/FinanceUi";

interface FpoDashboardDto {
  fpoId: number | null;
  fpoName: string | null;
  location: string | null;
  operatingArea: string | null;
  verificationStatus: string | null;
  callerRole: string | null;
  activeMemberCount: number;
  activeAggregationCount: number;
  activeCollaborationsCount: number;
  aggregations: { id: number; cropName: string; totalQuantity: number; unit: string; status: string }[];
  members: { membershipId: number; memberName: string; role: string; status: string }[];
  collaborations: {
    id: number;
    collaborationReference: string;
    requesterFpoId: number;
    requesterFpoName: string;
    partnerFpoId: number;
    partnerFpoName: string;
    status: string;
  }[];
  networkOpportunities: {
    id: number;
    ownerFpoName: string;
    opportunityType: string;
    cropName: string;
    quantity: number;
    unit: string;
    visibility: string;
  }[];
}

export default function FpoDashboard() {
  const [data, setData] = useState<FpoDashboardDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await apiClient.request<FpoDashboardDto>("/api/fpo/my-dashboard"));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load FPO dashboard");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await load();
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  return (
    <div className="p-6 lg:p-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-[#168653]">FPO Hybrid Network</p>
          <h1 className="text-2xl font-bold text-[#174B35]">
            {data?.fpoName ?? "FPO Organization Dashboard"}
          </h1>
          {data?.location && (
            <p className="text-sm text-[#64748B] mt-1">
              {data.location} • {data.callerRole ?? "MEMBER"}
            </p>
          )}
        </div>
        <button
          type="button"
          onClick={() => void load()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          Refresh
        </button>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      {!loading && data && data.fpoId == null ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <Building2 className="mx-auto h-10 w-10 text-[#168653]/60" />
          <p className="mt-3 text-sm font-semibold text-[#1E2933]">No active FPO organization membership linked yet.</p>
          <Link href="/fpo/profile" className="mt-3 inline-block rounded-xl bg-[#174B35] px-4 py-2 text-xs font-semibold text-white">
            View FPO Profile
          </Link>
        </div>
      ) : data ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
              <div className="flex items-center justify-between text-xs text-[#64748B]">
                <span>Active Members</span>
                <Users className="h-4 w-4 text-[#168653]" />
              </div>
              <p className="mt-2 text-2xl font-bold text-[#174B35]">{data.activeMemberCount}</p>
            </div>
            <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
              <div className="flex items-center justify-between text-xs text-[#64748B]">
                <span>Active Aggregations</span>
                <Layers3 className="h-4 w-4 text-[#168653]" />
              </div>
              <p className="mt-2 text-2xl font-bold text-[#174B35]">{data.activeAggregationCount}</p>
            </div>
            <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
              <div className="flex items-center justify-between text-xs text-[#64748B]">
                <span>Hybrid FPO Collaborations</span>
                <Handshake className="h-4 w-4 text-[#168653]" />
              </div>
              <p className="mt-2 text-2xl font-bold text-[#168653]">{data.activeCollaborationsCount}</p>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
              <h2 className="text-base font-bold text-[#174B35]">Shared Network Opportunities</h2>
              {data.networkOpportunities.length === 0 ? (
                <p className="text-sm text-[#64748B]">No shared opportunities visible yet.</p>
              ) : (
                <div className="space-y-2">
                  {data.networkOpportunities.map((opp) => (
                    <div key={opp.id} className="flex items-center justify-between rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3 text-sm">
                      <div>
                        <p className="font-semibold text-[#174B35]">{opp.cropName} ({opp.quantity} {opp.unit})</p>
                        <p className="text-xs text-[#64748B]">{opp.ownerFpoName} • {opp.opportunityType}</p>
                      </div>
                      <FinanceStatusBadge status={opp.visibility} />
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
              <h2 className="text-base font-bold text-[#174B35]">FPO Collaborations</h2>
              {data.collaborations.length === 0 ? (
                <p className="text-sm text-[#64748B]">No inter-FPO collaborations requested yet.</p>
              ) : (
                <div className="space-y-2">
                  {data.collaborations.map((col) => (
                    <div key={col.id} className="flex items-center justify-between rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3 text-sm">
                      <div>
                        <p className="font-mono text-xs font-bold text-[#174B35]">{col.collaborationReference}</p>
                        <p className="text-xs text-[#64748B]">{col.requesterFpoName} ↔ {col.partnerFpoName}</p>
                      </div>
                      <FinanceStatusBadge status={col.status} />
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}
