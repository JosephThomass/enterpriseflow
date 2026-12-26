"use client";

import { useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import Pagination from "@/components/Pagination";
import type { Page } from "@/lib/api";
import { fmtDateTime, query } from "@/lib/format";
import { hasRole, loadSession } from "@/lib/session";
import { useApi } from "@/lib/useApi";

type Entry = { id: string; actorUserId: string | null; actorType: string; action: string; entityType: string | null; entityId: string | null; details: string | null; ipAddress: string | null; correlationId: string | null; occurredAt: string };
const ENTITY_TYPES = ["USER", "CLIENT", "API_KEY", "WORKFLOW", "VALIDATION_RULE", "TRANSACTION", "REPORT"];

export default function AuditPage() {
  const [action, setAction] = useState("");
  const [entityType, setEntityType] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [page, setPage] = useState(0);
  const isAdmin = hasRole(loadSession(), "ADMIN");
  const { data, error } = useApi<Page<Entry>>(isAdmin ? `/api/v1/audit-logs${query({ action, entityType, from, to, page, size: 50 })}` : null);
  const reset = (fn: (v: string) => void) => (v: string) => { setPage(0); fn(v); };

  if (!isAdmin) return <Alert kind="error">Only administrators can view the audit log.</Alert>;
  return (
    <div className="space-y-4">
      <PageHeader title="Audit log" subtitle="Append-only record of security-relevant and configuration changes." />
      <div className="flex flex-wrap gap-2 text-sm">
        <input placeholder="Action contains, e.g. LOGIN" value={action} onChange={(e) => reset(setAction)(e.target.value)} className="rounded border border-slate-300 px-3 py-2" />
        <select value={entityType} onChange={(e) => reset(setEntityType)(e.target.value)} className="rounded border border-slate-300 bg-white px-3 py-2">
          <option value="">All entities</option>
          {ENTITY_TYPES.map((t) => <option key={t}>{t}</option>)}
        </select>
        <input type="date" value={from} onChange={(e) => reset(setFrom)(e.target.value)} className="rounded border border-slate-300 px-2" />
        <input type="date" value={to} onChange={(e) => reset(setTo)(e.target.value)} className="rounded border border-slate-300 px-2" />
      </div>
      {error && <Alert kind="error">{error}</Alert>}
      <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500"><tr><th className="px-3 py-2">When</th><th className="px-3 py-2">Action</th><th className="px-3 py-2">Actor</th><th className="px-3 py-2">Entity</th><th className="px-3 py-2">Details</th><th className="px-3 py-2">IP / correlation</th></tr></thead>
          <tbody>
            {data?.content.map((e) => (
              <tr key={e.id} className="border-t border-slate-100 align-top">
                <td className="whitespace-nowrap px-3 py-2 text-xs">{fmtDateTime(e.occurredAt)}</td>
                <td className="px-3 py-2 font-medium">{e.action}</td>
                <td className="px-3 py-2 text-xs">{e.actorType}<br /><code className="text-[10px] text-slate-400">{e.actorUserId?.slice(0, 8)}</code></td>
                <td className="px-3 py-2 text-xs">{e.entityType}<br /><code className="text-[10px] text-slate-400">{e.entityId?.slice(0, 8)}</code></td>
                <td className="max-w-md px-3 py-2 text-xs">{e.details}</td>
                <td className="px-3 py-2 text-[10px] text-slate-500">{e.ipAddress}<br />{e.correlationId?.slice(0, 13)}</td>
              </tr>
            ))}
            {data?.content.length === 0 && <tr><td colSpan={6} className="px-3 py-8 text-center text-slate-500">No entries match.</td></tr>}
          </tbody>
        </table>
      </div>
      {data && <Pagination page={page} totalPages={data.totalPages} totalElements={data.totalElements} onChange={setPage} />}
    </div>
  );
}
