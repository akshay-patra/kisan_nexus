import Login from "./Login";

export default async function Page({
  searchParams,
}: {
  searchParams: Promise<{ reset?: string }>;
}) {
  const params = await searchParams;
  return <Login initialResetSuccess={params?.reset === "success"} />;
}
