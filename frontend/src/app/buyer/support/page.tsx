import BuyerCommunications from "../messages/BuyerCommunications";

type BuyerCommunicationSearchParams = {
  farmerId?: string | string[];
  listingId?: string | string[];
};

function firstSearchParam(value: string | string[] | undefined): string {
  return Array.isArray(value) ? value[0] ?? "" : value ?? "";
}

export default async function BuyerSupportPage({
  searchParams,
}: {
  searchParams: Promise<BuyerCommunicationSearchParams>;
}) {
  const params = await searchParams;
  return (
    <BuyerCommunications
      initialView="support"
      initialCounterpartyId={firstSearchParam(params.farmerId)}
      initialSupplyListingId={firstSearchParam(params.listingId)}
    />
  );
}
