import OfferDetailModule from "../../bids/[id]/OfferDetailModule";

export default async function FarmerNegotiationDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  return <OfferDetailModule offerId={Number(id)} backHref="/farmer/negotiations" />;
}
