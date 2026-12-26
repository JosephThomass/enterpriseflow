"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { logout } from "@/lib/api";
import type { Session } from "@/lib/session";

export default function Topbar({ session }: { session: Session }) {
  const router = useRouter();
  return (
    <header className="flex items-center justify-end gap-4 border-b border-slate-200 bg-white px-8 py-3 text-sm">
      <Link href="/profile/" className="text-slate-700 hover:text-indigo-700">
        {session.user.fullName}
        <span className="ml-2 text-xs text-slate-400">{session.user.roles.join(", ")}</span>
      </Link>
      <button
        onClick={async () => {
          await logout();
          router.replace("/login/");
        }}
        className="rounded border border-slate-300 px-3 py-1 text-slate-700 hover:bg-slate-50"
      >
        Sign out
      </button>
    </header>
  );
}
