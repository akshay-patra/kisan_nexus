import BuyerMarketplace, { type BuyerMarketplaceSearchParams } from "../BuyerMarketplace";

export default async function VerifiedHarvestMarketplacePage({
  searchParams,
}: {
  searchParams: Promise<BuyerMarketplaceSearchParams>;
}) {
  const params = await searchParams;
  return <BuyerMarketplace key={JSON.stringify(params)} verifiedOnly initialSearchParams={params} />;
}
