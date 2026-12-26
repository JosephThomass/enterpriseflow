"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { NAV_SECTIONS } from "@/lib/navigation";
import type { Session } from "@/lib/session";

export default function Sidebar({ session }: { session: Session }) {
  const pathname = usePathname();
  const allowed = (roles?: string[]) => !roles || roles.some((r) => session.user.roles.includes(r));
  // Highlight only the most specific matching entry (e.g. "Submit invoice", not also "Invoices").
  const clean = pathname.replace(/\/$/, "") || "/";
  const activeHref = NAV_SECTIONS.flatMap((s) => s.items).map((i) => i.href)
    .filter((h) => (h === "/" ? clean === "/" : clean === h || clean.startsWith(h + "/")))
    .sort((a, b) => b.length - a.length)[0];

  return (
    <aside className="w-60 shrink-0 border-r border-slate-200 bg-white">
      <div className="border-b border-slate-200 px-5 py-4">
        <p className="text-lg font-semibold text-indigo-700">EnterpriseFlow</p>
        <p className="text-xs text-slate-500">Invoice processing</p>
      </div>
      <nav className="space-y-5 px-3 py-4 text-sm">
        {NAV_SECTIONS.map((section) => {
          const items = section.items.filter((i) => allowed(i.roles));
          if (items.length === 0) return null;
          return (
            <div key={section.title}>
              <p className="mb-1 px-2 text-xs font-medium uppercase tracking-wide text-slate-400">{section.title}</p>
              <ul>
                {items.map((item) => {
                  const active = item.href === activeHref;
                  return item.built ? (
                    <li key={item.href}>
                      <Link href={item.href === "/" ? "/" : `${item.href}/`}
                        className={`block rounded px-2 py-1.5 ${active ? "bg-indigo-50 font-medium text-indigo-700" : "text-slate-700 hover:bg-slate-50"}`}>
                        {item.label}
                      </Link>
                    </li>
                  ) : (
                    <li key={item.href} className="flex items-center justify-between px-2 py-1.5 text-slate-400" title="Not built yet">
                      {item.label}
                      <span className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px]">planned</span>
                    </li>
                  );
                })}
              </ul>
            </div>
          );
        })}
      </nav>
    </aside>
  );
}
