"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { Loader2 } from "lucide-react";
import { useAuth } from "@/lib/auth/AuthContext";
import { getDashboardRouteForRole } from "@/lib/auth/authRoutes";
import type { UserRole } from "@/types/auth";

interface RequireAuthProps {
  allowedRoles?: UserRole[];
  children: React.ReactNode;
}

export function RequireAuth({ allowedRoles, children }: RequireAuthProps) {
  const router = useRouter();
  const { status, activeRole } = useAuth();

  const isRolePermitted =
    !allowedRoles || (activeRole !== null && allowedRoles.includes(activeRole));

  useEffect(() => {
    if (status === "unauthenticated") {
      router.replace("/login");
      return;
    }

    if (status === "authenticated" && !isRolePermitted) {
      router.replace(getDashboardRouteForRole(activeRole));
    }
  }, [status, isRolePermitted, activeRole, router]);

  if (status === "loading") {
    return (
      <div
        role="status"
        aria-live="polite"
        className="flex min-h-screen w-full flex-col items-center justify-center bg-[#F7FAF5] px-4 text-[#123D2B]"
      >
        <Loader2 className="h-8 w-8 animate-spin text-[#16804A]" />
        <p className="mt-3 text-sm font-medium text-[#40594B]">
          Verifying your session...
        </p>
      </div>
    );
  }

  if (status === "unauthenticated" || !isRolePermitted) {
    return (
      <div
        role="status"
        aria-live="polite"
        className="flex min-h-screen w-full flex-col items-center justify-center bg-[#F7FAF5] px-4 text-[#123D2B]"
      >
        <Loader2 className="h-7 w-7 animate-spin text-[#16804A]" />
        <p className="mt-3 text-sm font-medium text-[#40594B]">
          Redirecting...
        </p>
      </div>
    );
  }

  return <>{children}</>;
}
