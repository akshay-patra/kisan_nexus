import type { NextConfig } from "next";

const apiOrigin = (
  process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080/api/v1"
)
  .replace(/\/api\/v\d+\/?$/, "")
  .replace(/\/+$/, "");

const nextConfig: NextConfig = {
  async rewrites() {
    return [
      {
        source: "/api/auth/:path*",
        destination: `${apiOrigin}/api/auth/:path*`,
      },
      {
        source: "/api/user/:path*",
        destination: `${apiOrigin}/api/user/:path*`,
      },
      {
        source: "/api/farmer/:path*",
        destination: `${apiOrigin}/api/farmer/:path*`,
      },
      {
        source: "/api/notifications/:path*",
        destination: `${apiOrigin}/api/notifications/:path*`,
      },
    ];
  },
};

export default nextConfig;
