"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { LogOut } from "lucide-react";
import { RequireAuth } from "@/components/auth/RequireAuth";
import { useAuth } from "@/lib/auth/AuthContext";

export default function AdminLayout({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const { user, logout } = useAuth();
  const [loggingOut, setLoggingOut] = useState(false);

  const handleLogout = async () => {
    if (loggingOut) return;
    setLoggingOut(true);
    await logout();
    router.replace("/login");
  };

  return (
    <RequireAuth allowedRoles={["ADMIN"]}>
      <div className="min-h-screen bg-gray-50 flex flex-col md:flex-row">
        {/* Sidebar Navigation */}
        <aside className="w-full md:w-64 bg-gray-800 text-white shadow-md shrink-0 flex flex-col justify-between">
          <div>
            <div className="p-4 bg-gray-900 font-bold text-xl">Admin Portal</div>
            <nav className="p-4 space-y-2 flex flex-col">
              <Link href="/admin/dashboard" className="px-4 py-2 hover:bg-gray-700 rounded block">Dashboard</Link>
              <Link href="/admin/users" className="px-4 py-2 hover:bg-gray-700 rounded block">Users</Link>
              <Link href="/admin/listings" className="px-4 py-2 hover:bg-gray-700 rounded block">Listings</Link>
              <Link href="/admin/orders" className="px-4 py-2 hover:bg-gray-700 rounded block">Orders</Link>
              <Link href="/admin/impact" className="px-4 py-2 hover:bg-gray-700 rounded block">Impact</Link>
              <Link href="/admin/profile" className="px-4 py-2 hover:bg-gray-700 rounded block">Profile</Link>
            </nav>
          </div>
          <div className="p-4 border-t border-gray-700">
            {user && (
              <div className="mb-3 text-xs text-gray-300 truncate">
                {user.fullName}
              </div>
            )}
            <button
              type="button"
              disabled={loggingOut}
              onClick={handleLogout}
              className="flex w-full items-center gap-2 rounded px-4 py-2 text-sm font-medium text-gray-200 hover:bg-red-900/50 hover:text-white disabled:opacity-60"
            >
              <LogOut className="h-4 w-4" />
              {loggingOut ? "Logging out..." : "Logout"}
            </button>
          </div>
        </aside>

        {/* Main Content Area */}
        <div className="flex-1 flex flex-col min-w-0">
          <header className="bg-white shadow p-4 flex items-center justify-between sticky top-0 z-10">
            <h1 className="text-xl font-bold text-gray-800">Kisan Nexus</h1>
            <span className="bg-gray-200 text-gray-800 px-3 py-1 rounded-full text-sm font-medium">
              {user?.fullName ? `${user.fullName} (Admin)` : "Admin"}
            </span>
          </header>
          <main className="flex-1 p-6 overflow-auto">
            {children}
          </main>
        </div>
      </div>
    </RequireAuth>
  );
}
