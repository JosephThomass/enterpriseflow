"use client";

import type { Page } from "@/lib/api";
import type { Client } from "@/lib/types";
import { useApi } from "@/lib/useApi";

/** Dropdown of active clients. `allowAll` adds an "All clients" option (value ""). */
export default function ClientSelect({ value, onChange, allowAll = false, className = "" }: {
  value: string;
  onChange: (id: string) => void;
  allowAll?: boolean;
  className?: string;
}) {
  const { data } = useApi<Page<Client>>("/api/v1/clients?size=100&status=ACTIVE");
  return (
    <select value={value} onChange={(e) => onChange(e.target.value)}
      className={`rounded border border-slate-300 bg-white px-3 py-2 text-sm ${className}`}>
      {allowAll ? <option value="">All clients</option> : <option value="">Select a client…</option>}
      {data?.content.map((c) => (
        <option key={c.id} value={c.id}>{c.code} — {c.name}</option>
      ))}
    </select>
  );
}
