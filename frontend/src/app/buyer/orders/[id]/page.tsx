import BuyerOrderDetail from "./BuyerOrderDetail";

export default async function BuyerOrderDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  return <BuyerOrderDetail orderId={id} />;
}
