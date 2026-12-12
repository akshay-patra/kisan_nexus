import { Suspense } from "react";
import { FarmerLoadingState } from "@/components/farmer/FarmerUi";
import VerifiedHarvestModule from "./VerifiedHarvestModule";

export default function VerifiedHarvestPage() {
  return (
    <Suspense fallback={<FarmerLoadingState rows={4} />}>
      <VerifiedHarvestModule />
    </Suspense>
  );
}
