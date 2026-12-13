import CreateBuyerOffer from "./CreateBuyerOffer";

export default async function CreateBuyerOfferPage({
  searchParams,
}: {
  searchParams: Promise<{ listingId?: string; requirementId?: string }>;
}) {
  const params = await searchParams;
  return <CreateBuyerOffer listingId={params.listingId ?? ""} requirementId={params.requirementId ?? ""} />;
}
