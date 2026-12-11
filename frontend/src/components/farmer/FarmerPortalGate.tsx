"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { AlertCircle } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  ApiRequestError,
  fetchFarmerDashboardOverview,
  fetchFarmerIntelligence,
  type FarmerIntelligenceData,
  type FarmerPortalOverviewData,
} from "@/lib/farmerPortalApi";
import {
  FarmerErrorState,
  FarmerLoadingState,
} from "@/components/farmer/FarmerUi";

type LoadErrorKind = "unauthorized" | "error" | null;

function useScopedPortalLoader<T>(fetcher: () => Promise<T>) {
  const { authUser, authLoading } = useI18n();
  const [state, setState] = useState<{
    ownerId: number | null;
    data: T | null;
    loading: boolean;
    error: LoadErrorKind;
  }>({
    ownerId: null,
    data: null,
    loading: false,
    error: null,
  });

  const activeUserId = authUser?.id ?? null;

  const reload = useCallback(async () => {
    if (!activeUserId) return;
    setState((prev) => ({
      ownerId: activeUserId,
      data: prev.ownerId === activeUserId ? prev.data : null,
      loading: true,
      error: null,
    }));

    try {
      const payload = await fetcher();
      setState({
        ownerId: activeUserId,
        data: payload,
        loading: false,
        error: null,
      });
    } catch (error) {
      const errKind: LoadErrorKind =
        error instanceof ApiRequestError &&
        (error.status === 401 || error.status === 403)
          ? "unauthorized"
          : "error";
      setState({
        ownerId: activeUserId,
        data: null,
        loading: false,
        error: errKind,
      });
    }
  }, [activeUserId, fetcher]);

  useEffect(() => {
    if (authLoading || !activeUserId) return;
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await reload();
    });
    return () => {
      cancelled = true;
    };
  }, [authLoading, activeUserId, reload]);

  const scoped = activeUserId && state.ownerId === activeUserId ? state : null;
  const data = scoped?.data ?? null;
  const loading = authLoading || (Boolean(activeUserId) && (scoped ? scoped.loading : true));
  const error: LoadErrorKind =
    !authLoading && !activeUserId ? "unauthorized" : scoped?.error ?? null;

  return { data, loading, error, reload };
}

export function useFarmerDashboardData() {
  return useScopedPortalLoader<FarmerPortalOverviewData>(
    fetchFarmerDashboardOverview
  );
}

export function useFarmerIntelligenceData() {
  return useScopedPortalLoader<FarmerIntelligenceData>(fetchFarmerIntelligence);
}

export function FarmerPortalGate({
  loading,
  error,
  onRetry,
  children,
}: {
  loading: boolean;
  error: LoadErrorKind;
  onRetry: () => void;
  children: React.ReactNode;
}) {
  const t = useTranslations("farmer.stage3");
  const tCommon = useTranslations("common");

  if (loading) {
    return (
      <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
        <FarmerLoadingState rows={4} />
      </div>
    );
  }

  if (error === "unauthorized") {
    return (
      <div className="mx-auto flex w-full max-w-2xl flex-1 items-center justify-center px-4 py-12 sm:px-6">
        <div className="w-full rounded-2xl border border-[#E5EAE5] bg-white p-8 text-center shadow-xs">
          <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-[#EAF7EF] text-[#168653]">
            <AlertCircle className="h-6 w-6" />
          </div>
          <h1 className="mt-4 text-xl font-bold text-[#1E2933]">
            {t("authRequiredTitle")}
          </h1>
          <p className="mt-2 text-sm text-[#64748B]">
            {t("authRequiredSubtitle")}
          </p>
          <Link
            href="/login"
            className="mt-6 inline-flex min-h-11 items-center justify-center rounded-xl bg-[#174B35] px-6 py-2.5 text-sm font-semibold text-white hover:bg-[#168653]"
          >
            {tCommon("actions.login")}
          </Link>
        </div>
      </div>
    );
  }

  if (error === "error") {
    return (
      <div className="mx-auto w-full max-w-2xl px-4 py-12 sm:px-6">
        <FarmerErrorState
          title={t("loadErrorTitle")}
          subtitle={t("loadErrorSubtitle")}
          retryLabel={t("retry")}
          onRetry={onRetry}
        />
      </div>
    );
  }

  return <>{children}</>;
}
