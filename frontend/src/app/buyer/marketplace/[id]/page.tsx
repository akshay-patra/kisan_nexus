import MarketplaceProductDetail from "./MarketplaceProductDetail";

export default async function MarketplaceProductPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  return <MarketplaceProductDetail listingId={id} />;
}
