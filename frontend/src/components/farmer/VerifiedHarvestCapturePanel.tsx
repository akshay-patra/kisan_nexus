"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import {
  AlertTriangle,
  Camera,
  CheckCircle2,
  Compass,
  Info,
  MapPin,
  RefreshCw,
  ShieldAlert,
  Trash2,
  Upload,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  createCaptureSession,
  Stage5ApiError,
  submitCaptureEvidence,
  type CaptureSessionDto,
  type SubmitEvidenceResponse,
  type SupplyDetailDto,
} from "@/lib/farmerStage5Api";

interface CapturedPhotoDraft {
  id: string;
  file: File;
  previewUrl: string;
  source: "CAMERA_CAPTURE" | "FILE_UPLOAD";
  capturedAt: string;
}

export function VerifiedHarvestCapturePanel({
  supply,
  onSubmitted,
}: {
  supply: SupplyDetailDto;
  onSubmitted?: (result: SubmitEvidenceResponse) => void;
}) {
  const t = useTranslations("farmer.stage5.verifiedHarvest");
  const tCommon = useTranslations("farmer.stage5.common");

  const [session, setSession] = useState<CaptureSessionDto | null>(null);
  const [startingSession, setStartingSession] = useState(false);
  const [cameraActive, setCameraActive] = useState(false);
  const [cameraError, setCameraError] = useState<string | null>(null);
  const [photos, setPhotos] = useState<CapturedPhotoDraft[]>([]);
  const [gpsStatus, setGpsStatus] = useState<"idle" | "capturing" | "captured" | "denied">("idle");
  const [gpsError, setGpsError] = useState<string | null>(null);
  const [latitude, setLatitude] = useState("");
  const [longitude, setLongitude] = useState("");
  const [accuracyMeters, setAccuracyMeters] = useState<number | null>(null);
  const [locationSource, setLocationSource] = useState<"BROWSER_GPS" | "MANUAL_FALLBACK" | null>(
    null
  );
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{
    tone: "success" | "error" | "info";
    message: string;
  } | null>(null);

  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);

  const stopCamera = useCallback(() => {
    if (streamRef.current) {
      for (const track of streamRef.current.getTracks()) {
        track.stop();
      }
      streamRef.current = null;
    }
    if (videoRef.current) {
      videoRef.current.srcObject = null;
    }
    setCameraActive(false);
  }, []);

  useEffect(() => {
    const resetTimer = window.setTimeout(() => {
      stopCamera();
      setSession(null);
      setPhotos((prev) => {
        for (const p of prev) {
          URL.revokeObjectURL(p.previewUrl);
        }
        return [];
      });
      setCameraError(null);
      setGpsStatus("idle");
      setGpsError(null);
      setLatitude("");
      setLongitude("");
      setAccuracyMeters(null);
      setLocationSource(null);
      setFeedback(null);
    }, 0);

    return () => window.clearTimeout(resetTimer);
  }, [supply.id, stopCamera]);

  useEffect(() => {
    return () => {
      stopCamera();
      for (const p of photos) {
        URL.revokeObjectURL(p.previewUrl);
      }
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [stopCamera]);

  const handleStartSession = async () => {
    setStartingSession(true);
    setFeedback(null);
    try {
      const created = await createCaptureSession({
        supplyListingId: supply.id,
        farmId: supply.farmId,
        cropId: supply.cropId,
      });
      setSession(created);
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setStartingSession(false);
    }
  };

  const handleOpenCamera = async () => {
    setCameraError(null);
    setFeedback(null);
    if (typeof navigator === "undefined" || !navigator.mediaDevices?.getUserMedia) {
      setCameraError(t("cameraPermissionDenied"));
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: { ideal: "environment" } },
        audio: false,
      });
      streamRef.current = stream;
      setCameraActive(true);
      setTimeout(() => {
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          void videoRef.current.play().catch(() => {});
        }
      }, 50);
    } catch {
      setCameraError(t("cameraPermissionDenied"));
      setCameraActive(false);
    }
  };

  const handleCaptureFrame = () => {
    const video = videoRef.current;
    if (!video || video.videoWidth === 0 || video.videoHeight === 0) return;

    const canvas = document.createElement("canvas");
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);

    canvas.toBlob(
      (blob) => {
        if (!blob) return;
        const ts = new Date().toISOString();
        const file = new File([blob], `harvest-capture-${Date.now()}.jpg`, {
          type: "image/jpeg",
        });
        const previewUrl = URL.createObjectURL(blob);
        setPhotos((prev) => [
          ...prev,
          {
            id: `${Date.now()}-${Math.random()}`,
            file,
            previewUrl,
            source: "CAMERA_CAPTURE",
            capturedAt: ts,
          },
        ]);
      },
      "image/jpeg",
      0.9
    );
  };

  const handleFallbackFiles = (e: React.ChangeEvent<HTMLInputElement>) => {
    const list = e.target.files;
    if (!list) return;
    const ts = new Date().toISOString();
    const added: CapturedPhotoDraft[] = [];
    for (const file of Array.from(list)) {
      added.push({
        id: `${Date.now()}-${Math.random()}`,
        file,
        previewUrl: URL.createObjectURL(file),
        source: "FILE_UPLOAD",
        capturedAt: ts,
      });
    }
    setPhotos((prev) => [...prev, ...added]);
    e.target.value = "";
  };

  const removePhoto = (id: string) => {
    setPhotos((prev) => {
      const target = prev.find((p) => p.id === id);
      if (target) URL.revokeObjectURL(target.previewUrl);
      return prev.filter((p) => p.id !== id);
    });
  };

  const handleCaptureLocation = () => {
    setGpsError(null);
    if (typeof navigator === "undefined" || !navigator.geolocation) {
      setGpsStatus("denied");
      setGpsError(t("locationDenied"));
      return;
    }
    setGpsStatus("capturing");
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLatitude(pos.coords.latitude.toFixed(6));
        setLongitude(pos.coords.longitude.toFixed(6));
        setAccuracyMeters(Math.round(pos.coords.accuracy));
        setLocationSource("BROWSER_GPS");
        setGpsStatus("captured");
      },
      () => {
        setGpsStatus("denied");
        setGpsError(t("locationDenied"));
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  };

  const handleSubmitEvidence = async () => {
    if (!session || photos.length === 0 || submitting) return;
    setSubmitting(true);
    setFeedback(null);

    try {
      const hasAnyCamera = photos.some((p) => p.source === "CAMERA_CAPTURE");
      const evidenceSource = hasAnyCamera ? "CAMERA_CAPTURE" : "FILE_UPLOAD";

      const latNum = latitude.trim() ? Number(latitude) : null;
      const lngNum = longitude.trim() ? Number(longitude) : null;
      const effectiveLocSource =
        latNum !== null && lngNum !== null
          ? locationSource ?? "MANUAL_FALLBACK"
          : null;

      const res = await submitCaptureEvidence(supply.id, {
        sessionToken: session.sessionToken,
        challengeNonce: session.challengeNonce,
        evidenceSource,
        latitude: latNum,
        longitude: lngNum,
        accuracyMeters,
        locationSource: effectiveLocSource,
        deviceCapturedAt: photos[0].capturedAt,
        files: photos.map((p) => p.file),
        fileSources: photos.map((p) => p.source),
        fileCapturedAts: photos.map((p) => p.capturedAt),
      });

      stopCamera();
      for (const p of photos) URL.revokeObjectURL(p.previewUrl);
      setPhotos([]);
      setSession(null);

      const warningText =
        res.validationWarnings.length > 0 ? ` (${res.validationWarnings.join(" ")})` : "";
      setFeedback({
        tone: "success",
        message: `${t("submitSuccess")}${warningText}`,
      });
      onSubmitted?.(res);
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="grid gap-3 md:grid-cols-2">
        <div className="flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50/75 px-4 py-3 text-xs text-amber-900">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{t("limitationBanner")}</span>
        </div>
        <div className="flex items-start gap-2.5 rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 px-4 py-3 text-xs text-[#174B35]">
          <Info className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{t("privacyBanner")}</span>
        </div>
      </div>

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      {/* Step 1: Server-Issued Capture Session */}
      <FarmerInfoCard
        title={t("sessionActive")}
        subtitle={`${supply.productName} · #${supply.id}`}
        actions={
          !session ? (
            <FarmerButton onClick={() => void handleStartSession()} disabled={startingSession}>
              <ShieldAlert className="h-4 w-4" />
              {t("startSession")}
            </FarmerButton>
          ) : (
            <FarmerStatusBadge tone="success">
              <CheckCircle2 className="h-3.5 w-3.5" />
              {session.status}
            </FarmerStatusBadge>
          )
        }
      >
        {!session ? (
          <p className="text-sm text-[#64748B]">{t("subtitle")}</p>
        ) : (
          <div className="grid gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3.5 text-xs sm:grid-cols-3">
            <div>
              <p className="text-[#64748B]">Session Token</p>
              <p className="mt-0.5 truncate font-mono font-semibold text-[#1E2933]">
                {session.sessionToken}
              </p>
            </div>
            <div>
              <p className="text-[#64748B]">Challenge Nonce</p>
              <p className="mt-0.5 truncate font-mono text-[#1E2933]">
                {session.challengeNonce.slice(0, 18)}…
              </p>
            </div>
            <div>
              <p className="text-[#64748B]">
                {t("sessionExpiry", {
                  time: new Date(session.expiresAt).toLocaleTimeString(),
                })}
              </p>
            </div>
          </div>
        )}
      </FarmerInfoCard>

      {session && (
        <div className="grid gap-6 lg:grid-cols-12">
          {/* Step 2: Camera Capture + Fallback */}
          <div className="lg:col-span-7">
            <FarmerInfoCard
              title={t("capturePhoto")}
              actions={
                cameraActive ? (
                  <FarmerButton size="sm" variant="secondary" onClick={stopCamera}>
                    {t("stopCamera")}
                  </FarmerButton>
                ) : (
                  <FarmerButton size="sm" onClick={() => void handleOpenCamera()}>
                    <Camera className="h-4 w-4" />
                    {t("startCamera")}
                  </FarmerButton>
                )
              }
            >
              {cameraError && (
                <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-xs text-rose-800">
                  {cameraError}
                </div>
              )}

              {cameraActive && (
                <div className="mb-4 space-y-3">
                  <div className="overflow-hidden rounded-2xl border border-[#E5EAE5] bg-black">
                    <video
                      ref={videoRef}
                      playsInline
                      muted
                      className="max-h-72 w-full object-cover"
                    />
                  </div>
                  <FarmerButton onClick={handleCaptureFrame} className="w-full">
                    <Camera className="h-4 w-4" />
                    {t("capturePhoto")}
                  </FarmerButton>
                </div>
              )}

              <div className="rounded-xl border border-dashed border-[#E5EAE5] bg-[#F6F8F5] p-3.5">
                <label className="mb-1.5 block text-xs font-semibold text-[#1E2933]">
                  {t("fallbackUpload")}
                </label>
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  multiple
                  onChange={handleFallbackFiles}
                  className="block w-full text-xs text-[#64748B]"
                />
              </div>

              {photos.length > 0 && (
                <div className="mt-4 grid gap-3 sm:grid-cols-2">
                  {photos.map((p) => (
                    <div
                      key={p.id}
                      className="overflow-hidden rounded-xl border border-[#E5EAE5] bg-white"
                    >
                      {/* eslint-disable-next-line @next/next/no-img-element */}
                      <img
                        src={p.previewUrl}
                        alt={p.file.name}
                        className="h-36 w-full object-cover"
                      />
                      <div className="flex items-center justify-between gap-2 p-2.5 text-xs">
                        <FarmerStatusBadge
                          tone={p.source === "CAMERA_CAPTURE" ? "success" : "warning"}
                        >
                          {p.source === "CAMERA_CAPTURE" ? "Camera" : "Upload"}
                        </FarmerStatusBadge>
                        <div className="flex gap-1.5">
                          {p.source === "CAMERA_CAPTURE" && (
                            <button
                              type="button"
                              onClick={() => {
                                removePhoto(p.id);
                                void handleOpenCamera();
                              }}
                              className="inline-flex items-center gap-1 font-semibold text-[#168653] hover:underline"
                            >
                              <RefreshCw className="h-3 w-3" />
                              {t("retakePhoto")}
                            </button>
                          )}
                          <button
                            type="button"
                            onClick={() => removePhoto(p.id)}
                            className="inline-flex items-center gap-1 font-semibold text-rose-600 hover:underline"
                          >
                            <Trash2 className="h-3 w-3" />
                            {t("removePhoto")}
                          </button>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </FarmerInfoCard>
          </div>

          {/* Step 3: GPS & Location Evidence */}
          <div className="lg:col-span-5">
            <FarmerInfoCard
              title={t("captureLocation")}
              actions={
                <FarmerButton
                  size="sm"
                  variant="secondary"
                  onClick={handleCaptureLocation}
                  disabled={gpsStatus === "capturing"}
                >
                  <Compass className="h-4 w-4" />
                  {t("captureLocation")}
                </FarmerButton>
              }
            >
              {gpsError && (
                <div className="mb-3 rounded-xl border border-amber-200 bg-amber-50 px-3.5 py-2.5 text-xs text-amber-900">
                  {gpsError}
                </div>
              )}

              {gpsStatus === "captured" && accuracyMeters !== null && (
                <div className="mb-3 flex items-center gap-2 rounded-xl border border-[#168653]/25 bg-[#EAF7EF] px-3.5 py-2.5 text-xs font-semibold text-[#174B35]">
                  <MapPin className="h-4 w-4" />
                  <span>{t("gpsAccuracy", { meters: accuracyMeters })}</span>
                </div>
              )}

              <div className="space-y-3">
                <FarmerInput
                  label="Latitude"
                  type="number"
                  step="0.000001"
                  value={latitude}
                  onChange={(e) => {
                    setLatitude(e.target.value);
                    setLocationSource("MANUAL_FALLBACK");
                  }}
                />
                <FarmerInput
                  label="Longitude"
                  type="number"
                  step="0.000001"
                  value={longitude}
                  onChange={(e) => {
                    setLongitude(e.target.value);
                    setLocationSource("MANUAL_FALLBACK");
                  }}
                />
                {locationSource === "MANUAL_FALLBACK" && (
                  <FarmerStatusBadge tone="warning">{t("manualFallback")}</FarmerStatusBadge>
                )}
              </div>

              <div className="mt-5 border-t border-[#E5EAE5] pt-4">
                <FarmerButton
                  className="w-full"
                  disabled={photos.length === 0 || submitting}
                  onClick={() => void handleSubmitEvidence()}
                >
                  <Upload className="h-4 w-4" />
                  {submitting ? t("submitting") : t("submitEvidence")}
                </FarmerButton>
              </div>
            </FarmerInfoCard>
          </div>
        </div>
      )}
    </div>
  );
}
