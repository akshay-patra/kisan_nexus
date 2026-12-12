import OrderDetailModule from "./OrderDetailModule";

export default async function FarmerOrderDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  return <OrderDetailModule orderId={Number(id)} />;
}
