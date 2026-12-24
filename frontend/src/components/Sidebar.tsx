import Link from "next/link";
import { NAV_SECTIONS } from "@/lib/navigation";

export default function Sidebar() {
  return (
    <aside className="w-60 shrink-0 border-r border-slate-200 bg-white">
      <div className="px-5 py-4 border-b border-slate-200">
        <p className="text-lg font-semibold text-indigo-700">EnterpriseFlow</p>
        <p className="text-xs text-slate-500">Invoice processing</p>
      </div>
      <nav className="px-3 py-4 space-y-5 text-sm">
        {NAV_SECTIONS.map((section) => (
          <div key={section.title}>
            <p className="px-2 mb-1 text-xs font-medium uppercase tracking-wide text-slate-400">
              {section.title}
            </p>
            <ul>
              {section.items.map((item) =>
                item.built ? (
                  <li key={item.href}>
                    <Link href={item.href} className="block rounded px-2 py-1.5 text-slate-700 hover:bg-indigo-50 hover:text-indigo-700">
                      {item.label}
                    </Link>
                  </li>
                ) : (
                  <li key={item.href} className="flex items-center justify-between px-2 py-1.5 text-slate-400" title="Not built yet">
                    {item.label}
                    <span className="text-[10px] rounded bg-slate-100 px-1.5 py-0.5">planned</span>
                  </li>
                ),
              )}
            </ul>
          </div>
        ))}
      </nav>
    </aside>
  );
}
