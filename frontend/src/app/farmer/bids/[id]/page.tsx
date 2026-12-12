import OfferDetailModule from "./OfferDetailModule";

export default async function FarmerOfferDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  return <OfferDetailModule offerId={Number(id)} backHref="/farmer/bids" />;
}
