"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import Sidebar from "@/components/Sidebar";
import Topbar from "@/components/Topbar";
import { loadSession, type Session } from "@/lib/session";

/** Every dashboard page requires a session; without one the user is sent to the login page. */
export default function DashboardLayout({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const [session, setSession] = useState<Session | null>(null);

  useEffect(() => {
    const s = loadSession();
    if (!s) {
      router.replace("/login/");
    } else {
      setSession(s);
    }
  }, [router]);

  if (!session) return null;

  return (
    <div className="flex min-h-screen">
      <Sidebar session={session} />
      <div className="flex flex-1 flex-col">
        <Topbar session={session} />
        <main className="flex-1 p-8">{children}</main>
      </div>
    </div>
  );
}
