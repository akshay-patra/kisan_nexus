"use client";

import Image from "next/image";
import Link from "next/link";
import {
  ArrowRight,
  ArrowUpRight,
  BadgeCheck,
  BarChart3,
  Boxes,
  CheckCircle2,
  ChevronRight,
  ChevronUp,
  Leaf,
  MapPin,
  Menu,
  Route,
  ShieldCheck,
  Sparkles,
  TrendingUp,
  Truck,
  Users,
} from "lucide-react";

import { useEffect, useRef, useState } from "react";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";

export default function Home() {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const t = useTranslations("home");
  const tCommon = useTranslations("common");

  useEffect(() => {
    if (window.location.hash) {
      return;
    }
    const navEntry = performance.getEntriesByType(
      "navigation"
    )[0] as PerformanceNavigationTiming | undefined;
    if (navEntry?.type === "back_forward") {
      return;
    }
    if (window.scrollY > 0) {
      window.scrollTo({ top: 0, left: 0, behavior: "instant" });
    }
  }, []);

  return (
    <main className="min-h-screen overflow-x-clip bg-[#f7faf5] text-[#17221a]">
      {/* NAVBAR */}
      <header className="sticky top-0 z-50 border-b border-[#dce7dc]/80 bg-[#f7faf5]/90 backdrop-blur-xl">
        <div className="mx-auto flex min-h-18 max-w-7xl items-center justify-between gap-4 px-5 py-2 sm:px-8 lg:px-10">
          <Link href="/" className="group flex shrink-0 items-center gap-3 transition-opacity hover:opacity-95">
            <Image
              src="/kisan_nexus_web_logo.png"
              alt={tCommon("logoAlt")}
              width={44}
              height={44}
              priority
              className="h-11 w-11 shrink-0 rounded-xl object-contain shadow-xs transition-transform duration-300 group-hover:scale-105"
            />
            <div className="flex flex-col">
              <div className="flex items-center gap-2">
                <span className="whitespace-nowrap text-xl font-extrabold tracking-tight text-[#17221a]">
                  {tCommon("brandFirst")} <span className="text-[#176b3a]">{tCommon("brandSecond")}</span>
                </span>
              </div>
              <span className="hidden whitespace-nowrap text-[11px] font-medium tracking-wide text-[#59735d] sm:block">
                {tCommon("taglineHyphen")}
              </span>
            </div>
          </Link>

          <nav className="hidden items-center gap-5 lg:flex lg:gap-8">
            <a href="#how-it-works" className="nav-link whitespace-nowrap">
              {t("nav.howItWorks")}
            </a>
            <a href="#technology" className="nav-link whitespace-nowrap">
              {t("nav.technology")}
            </a>
            <a href="#impact" className="nav-link whitespace-nowrap">
              {t("nav.impact")}
            </a>
            <a href="#roles" className="nav-link whitespace-nowrap">
              {t("nav.forEveryone")}
            </a>
          </nav>

          <div className="hidden shrink-0 items-center gap-2 lg:flex lg:gap-3">
            <LanguageSwitcher variant="light" />

            <a
              href="/login"
              className="whitespace-nowrap rounded-xl px-4 py-2.5 text-sm font-semibold text-[#24502f] transition hover:bg-[#eaf2e9]"
            >
              {tCommon("actions.login")}
            </a>

            <a
              href="/register"
              className="whitespace-nowrap rounded-xl bg-[#176b3a] px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-[#12592f] hover:shadow-md"
            >
              {tCommon("actions.getStarted")}
            </a>
          </div>

          <button
            type="button"
            aria-label={mobileMenuOpen ? tCommon("navigation.collapseNav") : tCommon("navigation.expandNav")}
            className={`flex shrink-0 items-center gap-2 rounded-full px-3.5 py-1.5 text-xs font-semibold tracking-wide transition-all duration-200 lg:hidden ${mobileMenuOpen
                ? "border border-[#176b3a]/30 bg-[#eaf2e9] text-[#176b3a] shadow-xs ring-2 ring-[#176b3a]/20"
                : "border border-[#dce7dc] bg-white/90 text-[#24502f] hover:bg-[#eaf2e9] hover:border-[#c5d8c5]"
              }`}
            onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
          >
            {mobileMenuOpen ? (
              <>
                <span className="font-semibold">{tCommon("navigation.close")}</span>
                <div className="flex h-5 w-5 items-center justify-center rounded-full bg-[#176b3a] text-white">
                  <ChevronUp className="h-3.5 w-3.5" />
                </div>
              </>
            ) : (
              <>
                <span className="font-semibold">{tCommon("navigation.menu")}</span>
                <div className="flex h-5 w-5 items-center justify-center rounded-full bg-[#eaf2e9] text-[#176b3a]">
                  <Menu className="h-3.5 w-3.5" />
                </div>
              </>
            )}
          </button>
        </div>

        {mobileMenuOpen && (
          <div className="border-t border-[#dce7dc] bg-[#f7faf5]/95 px-5 py-5 backdrop-blur-md lg:hidden">
            <div className="flex flex-col gap-2">
              <a
                href="#how-it-works"
                className="mobile-nav-link"
                onClick={() => setMobileMenuOpen(false)}
              >
                {t("nav.howItWorks")}
              </a>
              <a
                href="#technology"
                className="mobile-nav-link"
                onClick={() => setMobileMenuOpen(false)}
              >
                {t("nav.technology")}
              </a>
              <a
                href="#impact"
                className="mobile-nav-link"
                onClick={() => setMobileMenuOpen(false)}
              >
                {t("nav.impact")}
              </a>
              <a
                href="#roles"
                className="mobile-nav-link"
                onClick={() => setMobileMenuOpen(false)}
              >
                {t("nav.forEveryone")}
              </a>
              <div className="mt-2 flex items-center justify-between border-t border-[#dce7dc] pt-3">
                <span className="text-xs font-semibold text-[#59735d]">
                  {tCommon("language.label")}
                </span>
                <LanguageSwitcher variant="light" />
              </div>
              <div className="mt-2 grid grid-cols-2 gap-2 border-t border-[#dce7dc] pt-3">
                <a
                  href="/login"
                  className="rounded-xl border border-[#dce7dc] bg-white px-4 py-2.5 text-center text-sm font-semibold text-[#24502f] hover:bg-[#eaf2e9]"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  {tCommon("actions.login")}
                </a>
                <a
                  href="/login"
                  className="rounded-xl bg-[#176b3a] px-4 py-2.5 text-center text-sm font-semibold text-white shadow-xs hover:bg-[#12592f]"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  {tCommon("actions.getStarted")}
                </a>
              </div>
            </div>
          </div>
        )}
      </header>

      {/* HERO */}
      <section className="relative overflow-x-clip">
        <div className="absolute left-1/2 top-0 -z-10 h-150 w-225 -translate-x-1/2 rounded-full bg-[#dff0df] opacity-60 blur-3xl" />

        <div className="mx-auto grid max-w-7xl items-center gap-12 px-5 pb-14 pt-8 sm:px-8 sm:pb-16 sm:pt-10 lg:grid-cols-[1.05fr_0.95fr] lg:gap-14 lg:px-10 lg:pb-16 lg:pt-12">
          <div>
            <div className="kn-hero-badge mb-6 inline-flex items-center gap-2 rounded-full border border-[#cfe2d0] bg-white/70 px-3.5 py-2 text-xs font-semibold text-[#176b3a] shadow-sm">
              <Sparkles className="h-3.5 w-3.5" />
              {t("hero.badge")}
            </div>

            <h1 className="max-w-3xl text-5xl font-bold leading-[1.05] tracking-[-0.04em] text-[#17221a] sm:text-6xl lg:text-7xl">
              <span className="kn-word kn-word-1">{t("hero.titleLine1Word1")}</span>{" "}
              <span className="kn-word kn-word-2">{t("hero.titleLine1Word2")}</span>{" "}
              <span className="kn-word kn-word-3">{t("hero.titleLine1Word3")}</span>
              <br />
              <span className="text-[#176b3a]">
                <span className="kn-word kn-word-4">{t("hero.titleLine2Word1")}</span>{" "}
                <span className="kn-word kn-word-5">{t("hero.titleLine2Word2")}</span>{" "}
                <span className="kn-word kn-word-6">{t("hero.titleLine2Word3")}</span>
              </span>
            </h1>

            <p className="kn-hero-sub mt-7 max-w-xl text-lg leading-8 text-[#607064] sm:text-xl">
              {t("hero.description")}
            </p>

            <div className="kn-hero-actions mt-9 flex flex-col gap-3 sm:flex-row">
              <a
                href="/register"
                className="group inline-flex items-center justify-center gap-2 rounded-xl bg-[#176b3a] px-6 py-3.5 text-sm font-bold text-white shadow-lg shadow-[#176b3a]/15 transition hover:-translate-y-0.5 hover:bg-[#12592f]"
              >
                {t("hero.primaryCta")}
                <ArrowRight className="h-4 w-4 transition group-hover:translate-x-1" />
              </a>

              <a
                href="#how-it-works"
                className="inline-flex items-center justify-center gap-2 rounded-xl border border-[#cad9ca] bg-white px-6 py-3.5 text-sm font-bold text-[#23442b] transition hover:border-[#a9c2aa] hover:bg-[#f1f7f0]"
              >
                {t("hero.secondaryCta")}
                <ChevronRight className="h-4 w-4" />
              </a>
            </div>

            <div className="mt-10 flex flex-wrap gap-x-6 gap-y-3 text-sm text-[#667568]">
              <div className="kn-trust-item-1 flex items-center gap-2">
                <CheckCircle2 className="h-4 w-4 text-[#176b3a]" />
                {t("hero.trustFarmerFirst")}
              </div>
              <div className="kn-trust-item-2 flex items-center gap-2">
                <CheckCircle2 className="h-4 w-4 text-[#176b3a]" />
                {t("hero.trustDataDriven")}
              </div>
              <div className="kn-trust-item-3 flex items-center gap-2">
                <CheckCircle2 className="h-4 w-4 text-[#176b3a]" />
                {t("hero.trustLogisticsAware")}
              </div>
            </div>
          </div>

          {/* HERO PRODUCT VISUAL */}
          <div className="relative mx-auto w-full max-w-[552px]">
            <div className="kn-hero-glow absolute -inset-4 rounded-4xl bg-[#176b3a]/15 blur-2xl" />

            <div className="kn-hero-container relative rounded-4xl border border-[#237a47] bg-[#176b3a] p-5 shadow-2xl shadow-[#173c25]/25 sm:p-6">
              {/* Top Live Header */}
              <div className="mb-3.5 flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="relative flex h-3 w-3 items-center justify-center">
                      <span className="kn-live-ring absolute inline-flex h-full w-full rounded-full bg-red-400/70" />
                      <span className="relative h-2 w-2 rounded-full bg-red-500 shadow-[0_0_8px_rgba(239,68,68,0.9)]" />
                    </span>
                    <p className="text-[11px] font-bold uppercase tracking-[0.16em] text-[#d5ebd8]">
                      {t("heroCard.liveHeader")}
                    </p>
                  </div>
                  <p className="mt-1 text-lg font-bold tracking-tight text-white">
                    {t("heroCard.title")}
                  </p>
                  <p className="mt-0.5 text-xs text-[#cce6d0]">
                    {t("heroCard.subtitle")}
                  </p>
                </div>

                <div className="inline-flex shrink-0 items-center gap-1.5 rounded-full border border-white/20 bg-white/15 px-3 py-1 text-xs font-semibold text-white">
                  <BadgeCheck className="h-3.5 w-3.5 text-[#86efac]" />
                  <span>{t("heroCard.bestMatchBadge")}</span>
                </div>
              </div>

              {/* 3-Step Visual Farm-to-Buyer Flow */}
              <div className="space-y-0">
                <SupplyCard
                  step={t("heroCard.step1Tag")}
                  icon={<Leaf className="h-4 w-4" />}
                  label={t("heroCard.step1Label")}
                  value={t("heroCard.step1Value")}
                  subtext={t("heroCard.step1Subtext")}
                  detail={t("heroCard.step1Detail")}
                  motionClass="kn-step-1"
                />

                <div className="relative ml-7 flex h-5 items-center border-l border-dashed border-white/40 pl-3.5">
                  <span className="kn-flow-dot-1 absolute -left-[4.5px] h-2 w-2 rounded-full bg-red-500 ring-2 ring-red-300/50 shadow-[0_0_10px_rgba(239,68,68,0.95)]" />
                  <span className="kn-flow-label-1 text-[11px] font-medium text-[#cce6d0]">
                    {t("heroCard.flow1")}
                  </span>
                </div>

                <SupplyCard
                  step={t("heroCard.step2Tag")}
                  icon={<Boxes className="h-4 w-4" />}
                  label={t("heroCard.step2Label")}
                  value={t("heroCard.step2Value")}
                  subtext={t("heroCard.step2Subtext")}
                  detail={t("heroCard.step2Detail")}
                  highlighted
                  showPin={false}
                  motionClass="kn-step-2"
                />

                <div className="relative ml-7 flex h-5 items-center border-l border-dashed border-white/40 pl-3.5">
                  <span className="kn-flow-dot-2 absolute -left-[4.5px] h-2 w-2 rounded-full bg-red-500 ring-2 ring-red-300/50 shadow-[0_0_10px_rgba(239,68,68,0.95)]" />
                  <span className="kn-flow-label-2 text-[11px] font-medium text-[#cce6d0]">
                    {t("heroCard.flow2")}
                  </span>
                </div>

                <SupplyCard
                  step={t("heroCard.step3Tag")}
                  icon={<Users className="h-4 w-4" />}
                  label={t("heroCard.step3Label")}
                  value={t("heroCard.step3Value")}
                  subtext={t("heroCard.step3Subtext")}
                  detail={t("heroCard.step3Detail")}
                  motionClass="kn-step-3"
                />
              </div>

              {/* Visual Demand & Delivery Cards */}
              <div className="mt-3.5 grid grid-cols-1 gap-3 sm:grid-cols-2">
                {/* Market Demand Card */}
                <div className="kn-inner-card kn-step-4 rounded-2xl border-2 border-[#e6efe7] bg-white p-3.5 shadow-sm">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-1.5 text-[#526356]">
                      <TrendingUp className="h-4 w-4 text-[#176b3a]" />
                      <span className="text-xs font-semibold">{t("heroCard.marketDemandTitle")}</span>
                    </div>
                    <span className="rounded-full bg-[#eaf5ec] px-2 py-0.5 text-[10px] font-bold text-[#176b3a]">
                      {t("heroCard.marketDemandBadge")}
                    </span>
                  </div>

                  <div className="mt-1.5 flex items-end justify-between gap-2">
                    <div>
                      <p className="text-xl font-bold tracking-tight text-[#17221a]">
                        {t("heroCard.marketDemandValue")}
                      </p>
                      <p className="text-[11px] font-medium text-[#6b7b6e]">
                        {t("heroCard.marketDemandSubtext")}
                      </p>
                    </div>

                    {/* Mini Visual Trend Bars */}
                    <div className="flex h-7 items-end gap-1" aria-hidden="true">
                      <span className="kn-demand-bar kn-demand-bar-1 h-2.5 w-1.5 rounded-full bg-[#cce6d0]" />
                      <span className="kn-demand-bar kn-demand-bar-2 h-3.5 w-1.5 rounded-full bg-[#a7d7b0]" />
                      <span className="kn-demand-bar kn-demand-bar-3 h-4.5 w-1.5 rounded-full bg-[#6dc080]" />
                      <span className="kn-demand-bar kn-demand-bar-4 h-5.5 w-1.5 rounded-full bg-[#3a9d5c]" />
                      <span className="kn-demand-bar kn-demand-bar-5 h-7 w-1.5 rounded-full bg-[#176b3a]" />
                    </div>
                  </div>
                </div>

                {/* Direct Pickup & Route Card */}
                <div className="kn-inner-card kn-step-5 rounded-2xl border-2 border-[#e6efe7] bg-white p-3.5 shadow-sm">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-1.5 text-[#526356]">
                      <Truck className="h-4 w-4 text-[#176b3a]" />
                      <span className="text-xs font-semibold">{t("heroCard.directPickupTitle")}</span>
                    </div>
                    <span className="rounded-full bg-[#eaf5ec] px-2 py-0.5 text-[10px] font-bold text-[#176b3a]">
                      {t("heroCard.directPickupBadge")}
                    </span>
                  </div>

                  <p className="mt-1.5 text-base font-bold tracking-tight text-[#17221a]">
                    {t("heroCard.directPickupRoute")}
                  </p>

                  {/* Animated Visual Route Line with Moving Truck */}
                  <div className="relative mt-2 flex h-3.5 items-center">
                    <span className="z-10 h-2 w-2 shrink-0 rounded-full bg-[#176b3a]" />
                    <div className="relative h-0.5 flex-1 overflow-hidden rounded-full bg-[#dce7dc]">
                      <div className="kn-route-fill h-full rounded-full bg-[#176b3a]" />
                    </div>
                    <span className="kn-pune-dot z-10 h-2 w-2 shrink-0 rounded-full bg-[#176b3a]" />
                    <div className="kn-truck-move absolute top-1/2 z-20 -translate-y-1/2 rounded-full bg-white p-0.5 shadow-xs">
                      <Truck className="h-3 w-3 text-[#176b3a]" />
                    </div>
                  </div>
                  <p className="mt-1 text-[11px] font-medium text-[#6b7b6e]">
                    {t("heroCard.directPickupSubtext")}
                  </p>
                </div>
              </div>

              {/* Simple Trust Footer */}
              <div className="mt-3.5 flex flex-wrap items-center justify-between gap-2 rounded-2xl border border-white/15 bg-white/10 px-3.5 py-2.5 text-[11px] font-medium text-[#e4f3e7]">
                <span className="flex items-center gap-1.5">
                  <CheckCircle2 className="h-3.5 w-3.5 text-[#86efac]" />
                  {t("heroCard.footerFairPrice")}
                </span>
                <span className="flex items-center gap-1.5">
                  <ShieldCheck className="h-3.5 w-3.5 text-[#86efac]" />
                  {t("heroCard.footerDirect")}
                </span>
              </div>
            </div>

            <div className="kn-pill-top absolute -right-2.5 -top-3.5 hidden items-center gap-2 rounded-full border border-[#d8e5d7] bg-white px-3.5 py-1.5 shadow-lg shadow-[#173c25]/15 sm:inline-flex">
              <span className="flex h-5 w-5 items-center justify-center rounded-full bg-[#eaf5ec] text-[#176b3a]">
                <BarChart3 className="h-3.5 w-3.5" />
              </span>
              <span className="text-xs font-semibold text-[#17221a]">
                {t("heroCard.floatingTop")}
              </span>
            </div>

            <div className="kn-pill-bottom absolute -bottom-3.5 -left-2.5 hidden items-center gap-2 rounded-full border border-[#d8e5d7] bg-white px-3.5 py-1.5 shadow-lg shadow-[#173c25]/15 sm:inline-flex">
              <span className="flex h-5 w-5 items-center justify-center rounded-full bg-[#eaf5ec] text-[#176b3a]">
                <Truck className="h-3.5 w-3.5" />
              </span>
              <span className="text-xs font-semibold text-[#17221a]">
                {t("heroCard.floatingBottom")}
              </span>
            </div>
          </div>
        </div>
      </section>

      {/* PRODUCT FLOW */}
      <section
        id="how-it-works"
        className="scroll-mt-18 border-y border-[#dfe9df] bg-white"
      >
        <div className="mx-auto max-w-7xl px-5 py-20 sm:px-8 lg:px-10">
          <div className="max-w-2xl">
            <p className="section-eyebrow">{t("howItWorks.eyebrow")}</p>
            <h2 className="section-title">
              {t("howItWorks.title")}
            </h2>
            <p className="section-description">
              {t("howItWorks.description")}
            </p>
          </div>

          <ProcessCoverflowCarousel />
        </div>
      </section>

      {/* TECHNOLOGY */}
      <section id="technology" className="scroll-mt-18 bg-[#f7faf5]">
        <div className="mx-auto grid max-w-7xl items-center gap-14 px-5 py-20 sm:px-8 lg:grid-cols-2 lg:px-10 lg:py-28">
          <div>
            <p className="section-eyebrow">{t("technology.eyebrow")}</p>

            <h2 className="section-title">
              {t("technology.title")}
            </h2>

            <p className="section-description">
              {t("technology.description")}
            </p>

            <div className="mt-9 space-y-5">
              <FeatureRow
                icon={<BarChart3 className="h-5 w-5" />}
                title={t("technology.features.forecastingTitle")}
                description={t("technology.features.forecastingDescription")}
              />

              <FeatureRow
                icon={<Sparkles className="h-5 w-5" />}
                title={t("technology.features.matchingTitle")}
                description={t("technology.features.matchingDescription")}
              />

              <FeatureRow
                icon={<Route className="h-5 w-5" />}
                title={t("technology.features.routingTitle")}
                description={t("technology.features.routingDescription")}
              />
            </div>
          </div>

          <AgriculturalIntelligenceDashboard />
        </div>
      </section>

      {/* IMPACT */}
      <section id="impact" className="scroll-mt-18 bg-[#173c25] text-white">
        <div className="mx-auto max-w-7xl px-5 py-20 sm:px-8 lg:px-10 lg:py-24">
          <div className="grid gap-12 lg:grid-cols-[0.8fr_1.2fr] lg:items-end">
            <div>
              <p className="text-xs font-bold uppercase tracking-[0.2em] text-[#a9d8b3]">
                {t("impact.eyebrow")}
              </p>

              <h2 className="mt-4 text-4xl font-bold tracking-[-0.03em] sm:text-5xl">
                {t("impact.titleLine1")}
                <br />
                {t("impact.titleLine2")}
              </h2>

              <p className="mt-5 max-w-lg leading-7 text-[#c4d8c7]">
                {t("impact.description")}
              </p>
            </div>

            <div className="grid gap-4 sm:grid-cols-3">
              <ImpactCard value={t("impact.cards.farmersValue")} label={t("impact.cards.farmersLabel")} />
              <ImpactCard value={t("impact.cards.aggregatedValue")} label={t("impact.cards.aggregatedLabel")} />
              <ImpactCard value={t("impact.cards.savingsValue")} label={t("impact.cards.savingsLabel")} />
            </div>
          </div>
        </div>
      </section>

      {/* ROLES */}
      <section id="roles" className="scroll-mt-18 bg-white">
        <div className="mx-auto max-w-7xl px-5 py-20 sm:px-8 lg:px-10 lg:py-24">
          <div className="mx-auto max-w-2xl text-center">
            <p className="section-eyebrow">{t("rolesSection.eyebrow")}</p>
            <h2 className="section-title">
              {t("rolesSection.title")}
            </h2>
          </div>

          <div className="mt-12 grid gap-5 md:grid-cols-3">
            <RoleCard
              icon={<Leaf className="h-6 w-6" />}
              title={t("rolesSection.farmersTitle")}
              description={t("rolesSection.farmersDescription")}
              href="/farmer/dashboard"
              ctaLabel={tCommon("actions.getStarted")}
            />

            <RoleCard
              icon={<Boxes className="h-6 w-6" />}
              title={t("rolesSection.fposTitle")}
              description={t("rolesSection.fposDescription")}
              href="/fpo/dashboard"
              ctaLabel={tCommon("actions.getStarted")}
            />

            <RoleCard
              icon={<Users className="h-6 w-6" />}
              title={t("rolesSection.buyersTitle")}
              description={t("rolesSection.buyersDescription")}
              href="/buyer/dashboard"
              ctaLabel={tCommon("actions.getStarted")}
            />
          </div>
        </div>
      </section>

      {/* FINAL CTA */}
      <section className="bg-[#f7faf5]">
        <div className="mx-auto max-w-7xl px-5 py-20 sm:px-8 lg:px-10 lg:py-28">
          <div className="relative overflow-hidden rounded-4xl bg-[#176b3a] px-6 py-14 text-center text-white shadow-2xl shadow-[#176b3a]/15 sm:px-12">
            <div className="absolute -right-20 -top-24 h-72 w-72 rounded-full bg-white/10 blur-2xl" />
            <div className="absolute -bottom-24 -left-20 h-72 w-72 rounded-full bg-black/10 blur-2xl" />

            <div className="relative">
              <p className="text-xs font-bold uppercase tracking-[0.2em] text-[#bce1c3]">
                {t("cta.eyebrow")}
              </p>

              <h2 className="mx-auto mt-4 max-w-2xl text-4xl font-bold tracking-[-0.03em] sm:text-5xl">
                {t("cta.title")}
              </h2>

              <p className="mx-auto mt-5 max-w-xl leading-7 text-[#d3ead7]">
                {t("cta.description")}
              </p>

              <a
                href="/register"
                className="mt-8 inline-flex items-center gap-2 rounded-xl bg-white px-6 py-3.5 text-sm font-bold text-[#176b3a] transition hover:-translate-y-0.5 hover:bg-[#f0f7f0]"
              >
                {tCommon("actions.getStarted")}
                <ArrowRight className="h-4 w-4" />
              </a>
            </div>
          </div>
        </div>
      </section>

      {/* FOOTER */}
      <footer className="border-t border-[#dfe9df] bg-linear-to-b from-[#f7faf5] to-[#edf4ec] text-[#1d2c21]">
        <div className="mx-auto max-w-7xl px-5 py-14 sm:px-8 lg:px-10">
          <div className="grid grid-cols-1 gap-10 md:grid-cols-2 lg:grid-cols-5">
            {/* Brand Column */}
            <div className="lg:col-span-2">
              <Link href="/" className="inline-flex items-center gap-3 group">
                <Image
                  src="/kisan_nexus_web_logo.png"
                  alt={tCommon("logoAlt")}
                  width={160}
                  height={48}
                  className="h-12 w-auto rounded-xl object-contain shadow-xs transition-transform group-hover:scale-105"
                />
                <div className="flex flex-col">
                  <div className="flex items-center gap-2">
                    <span className="text-xl font-extrabold tracking-tight text-[#17221a]">
                      {tCommon("brandFirst")} <span className="text-[#176b3a]">{tCommon("brandSecond")}</span>
                    </span>
                  </div>
                  <span className="text-[11px] font-medium tracking-wide text-[#59735d]">
                    {tCommon("taglineHyphen")}
                  </span>
                </div>
              </Link>

              {/* Tagline Highlight Badge */}
              <p className="mt-4 max-w-md text-sm leading-relaxed text-[#5f6e62]">
                {t("footer.description")}
              </p>

              {/* Network Status Indicator */}
              <div className="mt-5 inline-flex items-center gap-2.5 rounded-xl border border-[#d6e4d6] bg-white/70 px-3 py-1.5 text-xs font-medium text-[#2d4934] shadow-2xs">
                <span className="relative flex h-2 w-2">
                  <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-[#176b3a] opacity-75"></span>
                  <span className="relative inline-flex h-2 w-2 rounded-full bg-[#176b3a]"></span>
                </span>
                <span>{t("footer.networkStatus")}</span>
              </div>
            </div>

            {/* Platform Column */}
            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-[#176b3a]">
                {t("footer.platformHeading")}
              </h4>
              <ul className="mt-4 space-y-2.5 text-sm font-medium text-[#556457]">
                <li>
                  <a href="#how-it-works" className="transition-colors hover:text-[#176b3a]">
                    {t("footer.platformHowItWorks")}
                  </a>
                </li>
                <li>
                  <a href="#technology" className="transition-colors hover:text-[#176b3a]">
                    {t("footer.platformAiTech")}
                  </a>
                </li>
                <li>
                  <a href="#impact" className="transition-colors hover:text-[#176b3a]">
                    {t("footer.platformImpact")}
                  </a>
                </li>
                <li>
                  <a href="#roles" className="transition-colors hover:text-[#176b3a]">
                    {t("footer.platformRoles")}
                  </a>
                </li>
              </ul>
            </div>

            {/* Stakeholder Portals */}
            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-[#176b3a]">
                {t("footer.hubsHeading")}
              </h4>
              <ul className="mt-4 space-y-2.5 text-sm font-medium text-[#556457]">
                <li>
                  <Link href="/farmer/dashboard" className="flex items-center gap-1.5 transition-colors hover:text-[#176b3a]">
                    <span>{t("footer.hubsFarmers")}</span>
                    <ArrowUpRight className="h-3 w-3 opacity-60" />
                  </Link>
                </li>
                <li>
                  <Link href="/fpo/dashboard" className="flex items-center gap-1.5 transition-colors hover:text-[#176b3a]">
                    <span>{t("footer.hubsFpo")}</span>
                    <ArrowUpRight className="h-3 w-3 opacity-60" />
                  </Link>
                </li>
                <li>
                  <Link href="/buyer/dashboard" className="flex items-center gap-1.5 transition-colors hover:text-[#176b3a]">
                    <span>{t("footer.hubsBuyers")}</span>
                    <ArrowUpRight className="h-3 w-3 opacity-60" />
                  </Link>
                </li>
                <li>
                  <Link href="/login" className="flex items-center gap-1.5 transition-colors hover:text-[#176b3a]">
                    <span>{t("footer.hubsSignIn")}</span>
                    <ArrowUpRight className="h-3 w-3 opacity-60" />
                  </Link>
                </li>
              </ul>
            </div>

            {/* Trust & Security */}
            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-[#176b3a]">
                {t("footer.trustHeading")}
              </h4>
              <ul className="mt-4 space-y-2.5 text-sm font-medium text-[#556457]">
                <li className="flex items-center gap-1.5 text-[#3b5440]">
                  <ShieldCheck className="h-4 w-4 text-[#176b3a]" />
                  <span>{t("footer.trustSafePayment")}</span>
                </li>
                <li className="flex items-center gap-1.5 text-[#3b5440]">
                  <CheckCircle2 className="h-4 w-4 text-[#176b3a]" />
                  <span>{t("footer.trustGrading")}</span>
                </li>
                <li className="flex items-center gap-1.5 text-[#3b5440]">
                  <TrendingUp className="h-4 w-4 shrink-0 text-[#176b3a]" />
                  <span>{t("footer.trustFairPrice")}</span>
                </li>
                <li className="flex items-center gap-1.5 text-[#3b5440]">
                  <BadgeCheck className="h-4 w-4 shrink-0 text-[#176b3a]" />
                  <span>{t("footer.trustVerifiedPartner")}</span>
                </li>
              </ul>
            </div>
          </div>

          {/* Sub-Footer / Copyright Bar */}
          <div className="mt-12 flex flex-col items-center justify-between gap-4 border-t border-[#dfe9df] pt-8 text-xs text-[#6e7d70] sm:flex-row">
            <p>
              {tCommon("copyrightRights", { year: new Date().getFullYear() })}
            </p>

            <div className="flex items-center gap-5">
              <a className="hover:text-[#176b3a]">{t("footer.privacyPolicy")}</a>
              <span className="text-[#c5d3c5]">•</span>
              <a className="hover:text-[#176b3a]">{t("footer.termsOfService")}</a>
            </div>
          </div>
        </div>
      </footer>
    </main>
  );
}

function SupplyCard({
  step,
  icon,
  label,
  value,
  subtext,
  detail,
  highlighted = false,
  showPin = true,
  motionClass = "",
}: {
  step: string;
  icon: React.ReactNode;
  label: string;
  value: string;
  subtext: string;
  detail: string;
  highlighted?: boolean;
  showPin?: boolean;
  motionClass?: string;
}) {
  return (
    <div
      className={`kn-inner-card ${motionClass} flex items-center gap-3 rounded-2xl border-2 px-3.5 py-3 shadow-sm ${
        highlighted
          ? "border-[#bfe0c4] bg-white"
          : "border-[#e6efe7] bg-white"
      }`}
    >
      <div
        className={`flex h-9.5 w-9.5 shrink-0 items-center justify-center rounded-xl ${
          highlighted
            ? "bg-[#176b3a] text-white"
            : "bg-[#eaf5ec] text-[#176b3a]"
        }`}
      >
        {icon}
      </div>

      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-1.5">
          <span className="rounded-md bg-[#eaf5ec] px-1.5 py-0.5 text-[10px] font-bold uppercase tracking-wide text-[#176b3a]">
            {step}
          </span>
          <p className="text-xs font-semibold text-[#526356]">{label}</p>
        </div>
        <div className="mt-0.5 flex flex-wrap items-baseline gap-1.5">
          <p className="text-[17px] font-bold tracking-tight text-[#17221a]">
            {value}
          </p>
          <span className="text-[11px] font-medium text-[#6b7b6e]">
            • {subtext}
          </span>
        </div>
      </div>

      <div className="shrink-0 text-right">
        <p className="inline-flex items-center gap-1 rounded-full bg-[#f4f8f3] px-2.5 py-0.5 text-[11px] font-semibold text-[#2d4934]">
          {showPin ? (
            <MapPin className="h-3.5 w-3.5 text-[#176b3a]" />
          ) : (
            <ShieldCheck className="h-3.5 w-3.5 text-[#176b3a]" />
          )}
          <span>{detail}</span>
        </p>
      </div>
    </div>
  );
}

const PROCESS_STEPS = [
  {
    number: "01",
    icon: <TrendingUp className="h-5 w-5" />,
    titleKey: "howItWorks.steps.predictTitle",
    descriptionKey: "howItWorks.steps.predictDescription",
  },
  {
    number: "02",
    icon: <Boxes className="h-5 w-5" />,
    titleKey: "howItWorks.steps.aggregateTitle",
    descriptionKey: "howItWorks.steps.aggregateDescription",
  },
  {
    number: "03",
    icon: <Sparkles className="h-5 w-5" />,
    titleKey: "howItWorks.steps.matchTitle",
    descriptionKey: "howItWorks.steps.matchDescription",
  },
  {
    number: "04",
    icon: <Route className="h-5 w-5" />,
    titleKey: "howItWorks.steps.optimizeTitle",
    descriptionKey: "howItWorks.steps.optimizeDescription",
  },
];

function ProcessCoverflowCarousel() {
  const t = useTranslations("home");
  const [activeIndex, setActiveIndex] = useState(0);
  const [isPaused, setIsPaused] = useState(false);
  const [reducedMotion, setReducedMotion] = useState(false);

  useEffect(() => {
    const mediaQuery = window.matchMedia("(prefers-reduced-motion: reduce)");
    const syncMotion = () => setReducedMotion(mediaQuery.matches);
    const rafId = window.requestAnimationFrame(syncMotion);
    mediaQuery.addEventListener("change", syncMotion);

    return () => {
      window.cancelAnimationFrame(rafId);
      mediaQuery.removeEventListener("change", syncMotion);
    };
  }, []);

  useEffect(() => {
    if (reducedMotion || isPaused) return;

    const timer = window.setInterval(() => {
      setActiveIndex((prev) => (prev + 1) % PROCESS_STEPS.length);
    }, 1550);

    return () => window.clearInterval(timer);
  }, [reducedMotion, isPaused]);

  if (reducedMotion) {
    return (
      <div className="mt-12 grid gap-5 md:grid-cols-2 lg:grid-cols-4">
        {PROCESS_STEPS.map((step) => (
          <ProcessCard
            key={step.number}
            number={step.number}
            icon={step.icon}
            title={t(step.titleKey)}
            description={t(step.descriptionKey)}
          />
        ))}
      </div>
    );
  }

  return (
    <div
      role="region"
      aria-label={t("howItWorks.carouselAriaLabel")}
      className="relative mt-10 w-full overflow-hidden py-6"
      onMouseEnter={() => setIsPaused(true)}
      onMouseLeave={() => setIsPaused(false)}
    >
      <div className="kn-cf-stage relative mx-auto h-[290px] w-full max-w-5xl sm:h-[310px] lg:h-[325px]">
        <div className="kn-cf-active-glow" aria-hidden="true" />

        {PROCESS_STEPS.map((step, index) => {
          const slot =
            (((index - activeIndex) % PROCESS_STEPS.length) +
              PROCESS_STEPS.length) %
            PROCESS_STEPS.length;

          return (
            <article
              key={step.number}
              data-slot={slot}
              className="kn-cf-slot w-[245px] sm:w-[270px] lg:w-[300px]"
            >
              <ProcessCard
                number={step.number}
                icon={step.icon}
                title={t(step.titleKey)}
                description={t(step.descriptionKey)}
              />
            </article>
          );
        })}
      </div>
    </div>
  );
}

function ProcessCard({
  number,
  icon,
  title,
  description,
}: {
  number: string;
  icon: React.ReactNode;
  title: string;
  description: string;
}) {
  const cardRef = useRef<HTMLDivElement | null>(null);

  const handleMouseMove = (e: React.MouseEvent<HTMLDivElement>) => {
    if (
      window.innerWidth < 768 ||
      !window.matchMedia("(hover: hover) and (pointer: fine)").matches
    ) {
      return;
    }
    const card = cardRef.current;
    if (!card) return;
    const rect = card.getBoundingClientRect();
    const nx = (e.clientX - rect.left) / rect.width - 0.5;
    const ny = (e.clientY - rect.top) / rect.height - 0.5;
    card.style.setProperty("--rx", `${(-ny * 7).toFixed(2)}deg`);
    card.style.setProperty("--ry", `${(nx * 7).toFixed(2)}deg`);
    card.style.setProperty("--lift", "-5px");
    card.style.setProperty("--scale", "1.02");
  };

  const handleMouseLeave = () => {
    const card = cardRef.current;
    if (!card) return;
    card.style.setProperty("--rx", "0deg");
    card.style.setProperty("--ry", "0deg");
    card.style.setProperty("--lift", "0px");
    card.style.setProperty("--scale", "1");
  };

  return (
    <div
      ref={cardRef}
      onMouseMove={handleMouseMove}
      onMouseLeave={handleMouseLeave}
      className="kn-cf-card rounded-2xl p-6"
    >
      <div className="kn-cf-sweep" aria-hidden="true" />

      <div className="relative z-10 flex items-center justify-between">
        <div className="kn-cf-icon flex h-11 w-11 items-center justify-center rounded-xl bg-[#e7f5e9] text-[#176b3a] shadow-xs">
          {icon}
        </div>
        <span className="text-xs font-bold text-[#bce1c3]">{number}</span>
      </div>

      <h3 className="relative z-10 mt-6 text-lg font-bold text-white">
        {title}
      </h3>

      <p className="relative z-10 mt-2 text-sm leading-6 text-[#e4f3e7]">
        {description}
      </p>
    </div>
  );
}

function FeatureRow({
  icon,
  title,
  description,
}: {
  icon: React.ReactNode;
  title: string;
  description: string;
}) {
  return (
    <div className="flex gap-4">
      <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#e7f5e9] text-[#176b3a]">
        {icon}
      </div>

      <div>
        <h3 className="font-bold text-[#1d2c21]">{title}</h3>
        <p className="mt-1 text-sm leading-6 text-[#718071]">
          {description}
        </p>
      </div>
    </div>
  );
}

const FORECAST_DAY_KEYS = ["d1", "d2", "d3", "d4", "d5", "d6", "d7"] as const;

const FORECAST_SCENARIOS = [
  {
    demandKg: [130, 160, 145, 195, 175, 210, 225],
    supplyKg: [115, 148, 148, 176, 175, 198, 218],
    expectedTotalKg: 1240,
    trendPct: 18.4,
  },
  {
    demandKg: [138, 166, 152, 202, 184, 218, 230],
    supplyKg: [122, 164, 150, 185, 184, 206, 222],
    expectedTotalKg: 1290,
    trendPct: 21.2,
  },
] as const;

type ChartPoint = { x: number; y: number };

function buildSmoothCurvePath(points: ChartPoint[]): string {
  if (points.length === 0) return "";
  if (points.length === 1) return `M ${points[0].x} ${points[0].y}`;

  let path = `M ${points[0].x.toFixed(2)} ${points[0].y.toFixed(2)}`;
  for (let i = 0; i < points.length - 1; i++) {
    const p0 = points[Math.max(0, i - 1)];
    const p1 = points[i];
    const p2 = points[i + 1];
    const p3 = points[Math.min(points.length - 1, i + 2)];

    const cp1x = p1.x + (p2.x - p0.x) / 6;
    const cp1y = p1.y + (p2.y - p0.y) / 6;
    const cp2x = p2.x - (p3.x - p1.x) / 6;
    const cp2y = p2.y - (p3.y - p1.y) / 6;

    path += ` C ${cp1x.toFixed(2)} ${cp1y.toFixed(2)}, ${cp2x.toFixed(
      2
    )} ${cp2y.toFixed(2)}, ${p2.x.toFixed(2)} ${p2.y.toFixed(2)}`;
  }
  return path;
}

function buildAreaPath(points: ChartPoint[], baselineY: number): string {
  if (points.length === 0) return "";
  const curve = buildSmoothCurvePath(points);
  const last = points[points.length - 1];
  const first = points[0];
  return `${curve} L ${last.x.toFixed(2)} ${baselineY.toFixed(
    2
  )} L ${first.x.toFixed(2)} ${baselineY.toFixed(2)} Z`;
}

function AgriculturalIntelligenceDashboard() {
  const { formatNumber } = useI18n();
  const t = useTranslations("home");
  const tCommon = useTranslations("common");
  const forecastDays = FORECAST_DAY_KEYS.map((key) => tCommon(`days.${key}`));
  const panelRef = useRef<HTMLDivElement | null>(null);
  const [hasEntered, setHasEntered] = useState(false);
  const [reducedMotion, setReducedMotion] = useState(false);
  const [scenarioIdx, setScenarioIdx] = useState(0);
  const [activeDay, setActiveDay] = useState(3);

  const [displayDemand, setDisplayDemand] = useState<number[]>(() => [
    ...FORECAST_SCENARIOS[0].demandKg,
  ]);
  const [displaySupply, setDisplaySupply] = useState<number[]>(() => [
    ...FORECAST_SCENARIOS[0].supplyKg,
  ]);
  const [displayTotalKg, setDisplayTotalKg] = useState<number>(
    FORECAST_SCENARIOS[0].expectedTotalKg
  );
  const [displayTrendPct, setDisplayTrendPct] = useState<number>(
    FORECAST_SCENARIOS[0].trendPct
  );

  const prevValuesRef = useRef({
    demand: [...FORECAST_SCENARIOS[0].demandKg] as number[],
    supply: [...FORECAST_SCENARIOS[0].supplyKg] as number[],
    totalKg: 0,
    trendPct: 0,
  });

  useEffect(() => {
    const mediaQuery = window.matchMedia("(prefers-reduced-motion: reduce)");
    const syncMotion = () => setReducedMotion(mediaQuery.matches);
    const rafId = window.requestAnimationFrame(syncMotion);
    mediaQuery.addEventListener("change", syncMotion);
    return () => {
      window.cancelAnimationFrame(rafId);
      mediaQuery.removeEventListener("change", syncMotion);
    };
  }, []);

  useEffect(() => {
    const el = panelRef.current;
    if (!el) return;

    if (
      window.matchMedia("(prefers-reduced-motion: reduce)").matches ||
      typeof IntersectionObserver === "undefined"
    ) {
      const rafId = window.requestAnimationFrame(() => setHasEntered(true));
      return () => window.cancelAnimationFrame(rafId);
    }

    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting)) {
          setHasEntered(true);
          observer.disconnect();
        }
      },
      { threshold: 0.18 }
    );

    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  // Controlled KPI & chart value interpolation
  useEffect(() => {
    if (!hasEntered) return;

    const target = FORECAST_SCENARIOS[scenarioIdx];
    if (reducedMotion) {
      const rafId = window.requestAnimationFrame(() => {
        setDisplayDemand([...target.demandKg]);
        setDisplaySupply([...target.supplyKg]);
        setDisplayTotalKg(target.expectedTotalKg);
        setDisplayTrendPct(target.trendPct);
      });
      return () => window.cancelAnimationFrame(rafId);
    }

    const from = {
      demand: [...prevValuesRef.current.demand],
      supply: [...prevValuesRef.current.supply],
      totalKg: prevValuesRef.current.totalKg,
      trendPct: prevValuesRef.current.trendPct,
    };

    const duration = 1050;
    const startTime = performance.now();
    let rafId = 0;

    const tick = (now: number) => {
      const t = Math.min(1, (now - startTime) / duration);
      const eased = 1 - Math.pow(1 - t, 3);

      const nextDemand = target.demandKg.map(
        (val, i) => from.demand[i] + (val - from.demand[i]) * eased
      );
      const nextSupply = target.supplyKg.map(
        (val, i) => from.supply[i] + (val - from.supply[i]) * eased
      );
      const nextTotal =
        from.totalKg + (target.expectedTotalKg - from.totalKg) * eased;
      const nextTrend =
        from.trendPct + (target.trendPct - from.trendPct) * eased;

      setDisplayDemand(nextDemand);
      setDisplaySupply(nextSupply);
      setDisplayTotalKg(nextTotal);
      setDisplayTrendPct(nextTrend);

      if (t < 1) {
        rafId = window.requestAnimationFrame(tick);
      } else {
        prevValuesRef.current = {
          demand: [...target.demandKg],
          supply: [...target.supplyKg],
          totalKg: target.expectedTotalKg,
          trendPct: target.trendPct,
        };
      }
    };

    rafId = window.requestAnimationFrame(tick);
    return () => window.cancelAnimationFrame(rafId);
  }, [hasEntered, scenarioIdx, reducedMotion]);

  // Controlled day spotlight & gentle scenario transitions after entrance
  useEffect(() => {
    if (!hasEntered || reducedMotion) return;

    const dayTimer = window.setInterval(() => {
      setActiveDay((prev) => (prev + 1) % FORECAST_DAY_KEYS.length);
    }, 1350);

    const scenarioTimer = window.setInterval(() => {
      setScenarioIdx((prev) => (prev + 1) % FORECAST_SCENARIOS.length);
    }, 5400);

    return () => {
      window.clearInterval(dayTimer);
      window.clearInterval(scenarioTimer);
    };
  }, [hasEntered, reducedMotion]);

  // Main chart coordinates (viewBox 440x168)
  const chartW = 440;
  const chartH = 168;
  const padL = 22;
  const padR = 22;
  const padT = 26;
  const baseY = 142;
  const minVal = 95;
  const maxVal = 245;

  const demandPoints: ChartPoint[] = displayDemand.map((val, idx) => {
    const x =
      padL + (idx / (FORECAST_DAY_KEYS.length - 1)) * (chartW - padL - padR);
    const norm = (val - minVal) / (maxVal - minVal);
    const y = baseY - norm * (baseY - padT);
    return { x, y };
  });

  const demandLinePath = buildSmoothCurvePath(demandPoints);
  const demandAreaPath = buildAreaPath(demandPoints, baseY);
  const activePoint = demandPoints[activeDay];
  const activeDemandVal = Math.round(displayDemand[activeDay]);

  // Supply vs Demand comparison coordinates (viewBox 440x76)
  const compW = 440;
  const compBaseY = 64;
  const compTopY = 12;
  const compMin = 100;
  const compMax = 240;

  const toCompPoint = (val: number, idx: number): ChartPoint => {
    const x =
      padL + (idx / (FORECAST_DAY_KEYS.length - 1)) * (compW - padL - padR);
    const norm = (val - compMin) / (compMax - compMin);
    const y = compBaseY - norm * (compBaseY - compTopY);
    return { x, y };
  };

  const compDemandPts = displayDemand.map(toCompPoint);
  const compSupplyPts = displaySupply.map(toCompPoint);
  const compDemandPath = buildSmoothCurvePath(compDemandPts);
  const compSupplyPath = buildSmoothCurvePath(compSupplyPts);

  const alignedDays = FORECAST_DAY_KEYS.map((_, idx) => ({
    idx,
    diff: Math.abs(displayDemand[idx] - displaySupply[idx]),
    point: {
      x: compSupplyPts[idx].x,
      y: (compSupplyPts[idx].y + compDemandPts[idx].y) / 2,
    },
  })).filter((item) => item.diff <= 5);

  const tooltipX = Math.max(46, Math.min(chartW - 46, activePoint.x));
  const tooltipY = Math.max(16, activePoint.y - 18);

  return (
    <div ref={panelRef} className="relative w-full min-w-0">
      <div className="kn-dash-ambient" aria-hidden="true" />

      <div
        data-visible={hasEntered ? "true" : "false"}
        className="kn-dash-panel overflow-hidden rounded-4xl border border-[#d5e2d5] bg-white p-5 shadow-xl shadow-[#23442b]/8 sm:p-7"
      >
        {/* Preserved Dashboard Header */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.15em] text-[#879488]">
              {t("technology.dashboard.eyebrow")}
            </p>
            <h3 className="mt-1 text-xl font-bold text-[#1d2c21]">
              {t("technology.dashboard.title")}
            </h3>
          </div>

          <div className="inline-flex items-center gap-2 rounded-xl bg-[#e8f5e9] px-3 py-2 text-xs font-bold text-[#176b3a]">
            <span className="h-2 w-2 rounded-full bg-[#176b3a] opacity-80" />
            <span>{t("technology.dashboard.prototypeBadge")}</span>
          </div>
        </div>

        {/* Main Visualization: Live Demand Forecast Curve + Coordinated Bars */}
        <div className="mt-6 rounded-2xl border border-[#e7f0e7] bg-[#f9fbf8] p-3 sm:p-4">
          <svg
            viewBox={`0 0 ${chartW} ${chartH}`}
            className="h-44 w-full overflow-visible sm:h-48"
            role="img"
            aria-label={t("technology.dashboard.mainChartAriaLabel")}
          >
            <defs>
              <linearGradient id="knDemandAreaGrad" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#176b3a" stopOpacity="0.22" />
                <stop offset="100%" stopColor="#176b3a" stopOpacity="0.01" />
              </linearGradient>
              <linearGradient id="knBarGrad" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#3d915d" stopOpacity="0.34" />
                <stop offset="100%" stopColor="#3d915d" stopOpacity="0.08" />
              </linearGradient>
              <linearGradient id="knBarActiveGrad" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#176b3a" stopOpacity="0.52" />
                <stop offset="100%" stopColor="#3d915d" stopOpacity="0.14" />
              </linearGradient>
            </defs>

            {/* Subtle Horizontal Grid Lines */}
            <g className="kn-dash-grid">
              {[0.25, 0.5, 0.75, 1].map((step) => {
                const gy = padT + (baseY - padT) * step;
                return (
                  <line
                    key={step}
                    x1={padL - 8}
                    y1={gy}
                    x2={chartW - padR + 8}
                    y2={gy}
                    stroke="#dce7dc"
                    strokeDasharray="3 4"
                    strokeWidth="1"
                  />
                );
              })}
            </g>

            {/* Coordinated Background Forecast Bars */}
            {demandPoints.map((pt, idx) => {
              const isActive = idx === activeDay;
              const barH = hasEntered ? Math.max(8, baseY - pt.y) : 0;
              const barY = baseY - barH;
              return (
                <rect
                  key={FORECAST_DAY_KEYS[idx]}
                  x={pt.x - 10}
                  y={barY}
                  width={20}
                  height={barH}
                  rx={5}
                  fill={isActive ? "url(#knBarActiveGrad)" : "url(#knBarGrad)"}
                  style={{
                    transition:
                      "y 650ms cubic-bezier(0.22, 1, 0.36, 1), height 650ms cubic-bezier(0.22, 1, 0.36, 1)",
                    transitionDelay: `${idx * 45}ms`,
                  }}
                />
              );
            })}

            {/* Soft Green Area Under Curve */}
            <path
              d={demandAreaPath}
              fill="url(#knDemandAreaGrad)"
              className="kn-dash-area"
            />

            {/* Progressive Emerald Demand Line */}
            <path
              d={demandLinePath}
              fill="none"
              stroke="#176b3a"
              strokeWidth="2.75"
              strokeLinecap="round"
              strokeLinejoin="round"
              className="kn-dash-line"
            />

            {/* Data Points */}
            {demandPoints.map((pt, idx) => {
              const isActive = idx === activeDay;
              return (
                <g
                  key={FORECAST_DAY_KEYS[idx]}
                  className="kn-dash-point"
                  style={
                    {
                      "--pt-delay": `${0.75 + idx * 0.11}s`,
                    } as React.CSSProperties
                  }
                >
                  {isActive && (
                    <circle
                      cx={pt.x}
                      cy={pt.y}
                      r={10}
                      fill="#176b3a"
                      className="kn-dash-active-ring"
                    />
                  )}
                  <circle
                    cx={pt.x}
                    cy={pt.y}
                    r={isActive ? 4.8 : 3.5}
                    fill={isActive ? "#176b3a" : "#ffffff"}
                    stroke="#176b3a"
                    strokeWidth={isActive ? 2.2 : 2}
                    style={{ transition: "r 280ms ease, fill 280ms ease" }}
                  />
                </g>
              );
            })}

            {/* Active Day Readout Pill */}
            <g
              style={{
                transform: `translate(${tooltipX}px, ${tooltipY}px)`,
                transition: "transform 450ms cubic-bezier(0.22, 1, 0.36, 1)",
              }}
            >
              <rect
                x={-38}
                y={-12}
                width={76}
                height={20}
                rx={10}
                fill="#176b3a"
              />
              <text
                x={0}
                y={1.5}
                textAnchor="middle"
                fill="#ffffff"
                fontSize="10"
                fontWeight="700"
              >
                {t("technology.dashboard.activeTooltip", {
                  day: forecastDays[activeDay],
                  val: activeDemandVal,
                })}
              </text>
            </g>

            {/* D1 - D7 X-Axis Labels */}
            {demandPoints.map((pt, idx) => {
              const isActive = idx === activeDay;
              return (
                <text
                  key={FORECAST_DAY_KEYS[idx]}
                  x={pt.x}
                  y={160}
                  textAnchor="middle"
                  fontSize="10"
                  fontWeight={isActive ? "700" : "600"}
                  fill={isActive ? "#176b3a" : "#89958a"}
                  style={{ transition: "fill 250ms ease" }}
                >
                  {forecastDays[idx]}
                </text>
              );
            })}
          </svg>
        </div>

        {/* Secondary Visualization: Farmer Supply vs. Buyer Demand */}
        <div className="mt-4 rounded-2xl border border-[#e3ede3] bg-[#f4f8f3] p-3.5 sm:p-4">
          <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-3 text-[11px] font-semibold">
              <span className="inline-flex items-center gap-1.5 text-[#1d2c21]">
                <span className="h-2 w-2 rounded-full bg-[#176b3a]" />
                {t("technology.dashboard.farmerSupply")}
              </span>
              <span className="inline-flex items-center gap-1.5 text-[#6b532e]">
                <span className="h-2 w-2 rounded-full bg-[#d97706]" />
                {t("technology.dashboard.buyerDemand")}
              </span>
            </div>

            <span className="inline-flex items-center gap-1 rounded-full bg-[#e7f5e9] px-2.5 py-0.5 text-[10px] font-bold text-[#176b3a]">
              <span className="h-1.5 w-1.5 rounded-full bg-[#176b3a]" />
              {alignedDays.length > 0
                ? t("technology.dashboard.alignedPrefix", {
                    days: alignedDays
                      .map((d) => forecastDays[d.idx])
                      .join(" & "),
                  })
                : t("technology.dashboard.matchingCurve")}
            </span>
          </div>

          <svg
            viewBox={`0 0 ${compW} 76`}
            className="h-16 w-full overflow-visible"
            role="img"
            aria-label={t("technology.dashboard.comparisonChartAriaLabel")}
          >
            <line
              x1={padL - 8}
              y1={38}
              x2={compW - padR + 8}
              y2={38}
              stroke="#dce7dc"
              strokeDasharray="3 4"
              strokeWidth="1"
            />

            {/* Muted Amber Buyer Demand Line */}
            <path
              d={compDemandPath}
              fill="none"
              stroke="#d97706"
              strokeOpacity="0.82"
              strokeWidth="2"
              strokeLinecap="round"
              className="kn-dash-comp-line"
              style={{ "--comp-delay": "1.35s" } as React.CSSProperties}
            />

            {/* Emerald Green Farmer Supply Line */}
            <path
              d={compSupplyPath}
              fill="none"
              stroke="#176b3a"
              strokeWidth="2.25"
              strokeLinecap="round"
              className="kn-dash-comp-line"
              style={{ "--comp-delay": "1.55s" } as React.CSSProperties}
            />

            {/* Supply-Demand Alignment Highlight Markers */}
            {alignedDays.map((item) => (
              <g key={item.idx}>
                <circle
                  cx={item.point.x}
                  cy={item.point.y}
                  r={7}
                  fill="#22c55e"
                  fillOpacity="0.22"
                  className="kn-dash-match-ring"
                />
                <circle
                  cx={item.point.x}
                  cy={item.point.y}
                  r={3.2}
                  fill="#176b3a"
                  stroke="#ffffff"
                  strokeWidth="1.5"
                />
              </g>
            ))}
          </svg>
        </div>

        {/* Preserved KPI Statistics with Rolling Animation */}
        <div className="mt-4 grid grid-cols-2 gap-3">
          <Metric
            label={t("technology.dashboard.expectedDemand")}
            value={t("technology.dashboard.expectedDemandValue", {
              kg: formatNumber(Math.round(displayTotalKg)),
            })}
          />
          <Metric
            label={t("technology.dashboard.trend")}
            value={`+${displayTrendPct.toFixed(1)}%`}
            highlight
          />
        </div>
      </div>
    </div>
  );
}

function Metric({
  label,
  value,
  highlight = false,
}: {
  label: string;
  value: string;
  highlight?: boolean;
}) {
  return (
    <div className="rounded-2xl border border-[#e3ede3] bg-[#f4f8f3] p-4">
      <p className="text-xs font-semibold text-[#839084]">{label}</p>
      <p
        className={`mt-1 text-lg font-bold tabular-nums ${
          highlight ? "text-[#176b3a]" : "text-[#1d2c21]"
        }`}
      >
        {value}
      </p>
    </div>
  );
}

function ImpactCard({ value, label }: { value: string; label: string }) {
  return (
    <div className="rounded-2xl border border-white/10 bg-white/10 p-5 backdrop-blur">
      <p className="text-3xl font-bold tracking-tight">{value}</p>
      <p className="mt-2 text-sm text-[#c3dac7]">{label}</p>
    </div>
  );
}

function RoleCard({
  icon,
  title,
  description,
  href = "/login",
  ctaLabel = "Get started",
}: {
  icon: React.ReactNode;
  title: string;
  description: string;
  href?: string;
  ctaLabel?: string;
}) {
  return (
    <div className="rounded-2xl border border-[#dce7dc] bg-[#f9fbf8] p-7 transition duration-300 hover:-translate-y-1 hover:border-[#b9d4bc] hover:bg-white hover:shadow-xl hover:shadow-[#23442b]/5">
      <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-[#e7f5e9] text-[#176b3a]">
        {icon}
      </div>

      <h3 className="mt-6 text-xl font-bold text-[#1d2c21]">{title}</h3>

      <p className="mt-3 text-sm leading-6 text-[#718071]">{description}</p>

      <a
        href={href}
        className="mt-6 inline-flex items-center gap-1.5 text-sm font-bold text-[#176b3a]"
      >
        {ctaLabel}
        <ArrowRight className="h-4 w-4" />
      </a>
    </div>
  );
}