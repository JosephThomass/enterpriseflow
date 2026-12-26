"use client";

import { useState } from "react";
import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import Alert from "@/components/Alert";
import ClientSelect from "@/components/ClientSelect";
import PageHeader from "@/components/PageHeader";
import { API_URL } from "@/lib/api";
import { fmtMs, isoDay, query } from "@/lib/format";
import { loadSession } from "@/lib/session";
import { useApi } from "@/lib/useApi";

type Summary = { total: number; successful: number; failed: number; deadLetter: number; pending: number; successRate: number; avgProcessingMs: number | null };
type Reports = { daily: { day: string; total: number; successful: number; failed: number }[]; failures: { failureCode: string; count: number }[] };
const STATUSES = ["SUCCESSFUL", "FAILED", "DEAD_LETTER", "PENDING", "RETRY_SCHEDULED", "PROCESSING"];

export default function ReportsPage() {
  const [from, setFrom] = useState(isoDay(29));
  const [to, setTo] = useState(isoDay(0));
  const [clientId, setClientId] = useState("");
  const [statuses, setStatuses] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);
  const q = query({ from, to, clientId });
  const summary = useApi<Summary>(`/api/v1/reports/summary${q}`);
  const reports = useApi<Reports>(`/api/v1/reports/transactions${q}`);

  async function download() {
    setError(null);
    const res = await fetch(`${API_URL}/api/v1/reports/export${query({ from, to, clientId, status: statuses })}`, {
      headers: { Authorization: `Bearer ${loadSession()?.accessToken ?? ""}` },
    });
    if (!res.ok) {
      setError(`Export failed (${res.status}).`);
      return;
    }
    const a = document.createElement("a");
    a.href = URL.createObjectURL(await res.blob());
    a.download = `transactions-${from}-to-${to}.csv`;
    a.click();
    URL.revokeObjectURL(a.href);
  }

  const s = summary.data;
  return (
    <div className="space-y-5">
      <PageHeader title="Reports & exports" subtitle="Pick a period and client, review the figures, and download the matching transactions as CSV." />
      <div className="flex flex-wrap items-center gap-2 rounded-lg border border-slate-200 bg-white p-4 text-sm">
        <ClientSelect value={clientId} onChange={setClientId} allowAll />
        <input type="date" value={from} onChange={(e) => setFrom(e.target.value)} className="rounded border border-slate-300 px-2 py-1.5" />
        <span>to</span>
        <input type="date" value={to} onChange={(e) => setTo(e.target.value)} className="rounded border border-slate-300 px-2 py-1.5" />
        <div className="flex flex-wrap gap-2">
          {STATUSES.map((st) => (
            <label key={st} className="flex items-center gap-1 text-xs">
              <input type="checkbox" checked={statuses.includes(st)} onChange={() => setStatuses(statuses.includes(st) ? statuses.filter((x) => x !== st) : [...statuses, st])} />
              {st}
            </label>
          ))}
        </div>
        <button onClick={() => void download()} className="ml-auto rounded bg-indigo-600 px-3 py-2 text-white hover:bg-indigo-700">Download CSV</button>
      </div>
      {(error || summary.error || reports.error) && <Alert kind="error">{error ?? summary.error ?? reports.error}</Alert>}
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        {[["Total", s?.total], ["Success rate", s ? `${s.successRate}%` : undefined], ["Failed + dead-letter", s ? s.failed + s.deadLetter : undefined], ["Avg processing", s ? fmtMs(s.avgProcessingMs) : undefined]].map(([label, v]) => (
          <div key={String(label)} className="rounded-lg border border-slate-200 bg-white p-3"><p className="text-xs uppercase text-slate-500">{label}</p><p className="text-xl font-semibold">{v ?? "—"}</p></div>
        ))}
      </div>
      <section className="rounded-lg border border-slate-200 bg-white p-4">
        <h2 className="mb-2 font-medium">Outcome by day</h2>
        <div className="h-72">
          <ResponsiveContainer>
            <BarChart data={reports.data?.daily ?? []}>
              <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
              <XAxis dataKey="day" fontSize={11} />
              <YAxis allowDecimals={false} fontSize={11} />
              <Tooltip />
              <Legend />
              <Bar dataKey="successful" stackId="a" fill="#059669" />
              <Bar dataKey="failed" stackId="a" fill="#dc2626" />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </section>
      <section className="rounded-lg border border-slate-200 bg-white p-4">
        <h2 className="mb-2 font-medium">Failure reasons</h2>
        <table className="w-full text-sm">
          <tbody>
            {reports.data?.failures.map((f) => <tr key={f.failureCode} className="border-t border-slate-100"><td className="py-1.5">{f.failureCode}</td><td className="text-right">{f.count}</td></tr>)}
            {reports.data?.failures.length === 0 && <tr><td className="py-3 text-slate-500">No failures in this period.</td></tr>}
          </tbody>
        </table>
      </section>
    </div>
  );
}
