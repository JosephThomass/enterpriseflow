"use client";

import { useState } from "react";
import { Bar, BarChart, CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import Alert from "@/components/Alert";
import ClientSelect from "@/components/ClientSelect";
import PageHeader from "@/components/PageHeader";
import { fmtMs, isoDay, query } from "@/lib/format";
import { useApi } from "@/lib/useApi";

type Summary = { total: number; successful: number; failed: number; deadLetter: number; pending: number; successRate: number; avgProcessingMs: number | null };
type Reports = {
  daily: { day: string; total: number; successful: number; failed: number }[];
  failures: { failureCode: string; count: number }[];
  clients: { clientId: string; clientCode: string; clientName: string; total: number; successful: number; failed: number; avgProcessingMs: number | null }[];
};

function Kpi({ label, value, tone = "text-slate-900" }: { label: string; value: string | number; tone?: string }) {
  return (
    <div className="rounded-lg border border-slate-200 bg-white p-4">
      <p className="text-xs uppercase tracking-wide text-slate-500">{label}</p>
      <p className={`mt-1 text-2xl font-semibold ${tone}`}>{value}</p>
    </div>
  );
}

export default function DashboardPage() {
  const [from, setFrom] = useState(isoDay(29));
  const [to, setTo] = useState(isoDay(0));
  const [clientId, setClientId] = useState("");
  const q = query({ from, to, clientId });
  const summary = useApi<Summary>(`/api/v1/reports/summary${q}`);
  const reports = useApi<Reports>(`/api/v1/reports/transactions${q}`);
  const s = summary.data;

  return (
    <div className="space-y-6">
      <PageHeader title="Dashboard" subtitle="Live figures from the transactions table."
        actions={
          <>
            <ClientSelect value={clientId} onChange={setClientId} allowAll />
            <input type="date" value={from} onChange={(e) => setFrom(e.target.value)} className="rounded border border-slate-300 px-2 text-sm" />
            <input type="date" value={to} onChange={(e) => setTo(e.target.value)} className="rounded border border-slate-300 px-2 text-sm" />
          </>
        } />
      {(summary.error || reports.error) && <Alert kind="error">{summary.error ?? reports.error}</Alert>}

      <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
        <Kpi label="Invoices received" value={s?.total ?? "—"} />
        <Kpi label="Successful" value={s?.successful ?? "—"} tone="text-emerald-700" />
        <Kpi label="Failed" value={s ? s.failed + s.deadLetter : "—"} tone="text-red-700" />
        <Kpi label="Pending" value={s?.pending ?? "—"} tone="text-amber-700" />
        <Kpi label="Success rate" value={s ? `${s.successRate}%` : "—"} />
        <Kpi label="Avg processing" value={s ? fmtMs(s.avgProcessingMs) : "—"} />
      </div>

      <div className="grid gap-6 xl:grid-cols-3">
        <section className="rounded-lg border border-slate-200 bg-white p-4 xl:col-span-2">
          <h2 className="mb-3 font-medium">Daily transaction volume</h2>
          <div className="h-72">
            <ResponsiveContainer>
              <LineChart data={reports.data?.daily ?? []}>
                <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                <XAxis dataKey="day" fontSize={11} />
                <YAxis allowDecimals={false} fontSize={11} />
                <Tooltip />
                <Legend />
                <Line type="monotone" dataKey="total" stroke="#4f46e5" strokeWidth={2} />
                <Line type="monotone" dataKey="successful" stroke="#059669" />
                <Line type="monotone" dataKey="failed" stroke="#dc2626" />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </section>
        <section className="rounded-lg border border-slate-200 bg-white p-4">
          <h2 className="mb-3 font-medium">Failure distribution</h2>
          <div className="h-72">
            {reports.data && reports.data.failures.length === 0 ? (
              <p className="pt-24 text-center text-sm text-slate-500">No failures in this period.</p>
            ) : (
              <ResponsiveContainer>
                <BarChart data={reports.data?.failures ?? []} layout="vertical" margin={{ left: 40 }}>
                  <XAxis type="number" allowDecimals={false} fontSize={11} />
                  <YAxis type="category" dataKey="failureCode" fontSize={10} width={140} />
                  <Tooltip />
                  <Bar dataKey="count" fill="#dc2626" />
                </BarChart>
              </ResponsiveContainer>
            )}
          </div>
        </section>
      </div>

      <section className="rounded-lg border border-slate-200 bg-white">
        <h2 className="border-b border-slate-200 px-4 py-3 font-medium">Client-wise statistics</h2>
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
            <tr><th className="px-4 py-2">Client</th><th className="px-4 py-2">Total</th><th className="px-4 py-2">Successful</th><th className="px-4 py-2">Failed</th><th className="px-4 py-2">Avg processing</th></tr>
          </thead>
          <tbody>
            {reports.data?.clients.map((c) => (
              <tr key={c.clientId} className="border-t border-slate-100">
                <td className="px-4 py-2"><span className="font-medium">{c.clientCode}</span> <span className="text-slate-500">{c.clientName}</span></td>
                <td className="px-4 py-2">{c.total}</td>
                <td className="px-4 py-2 text-emerald-700">{c.successful}</td>
                <td className="px-4 py-2 text-red-700">{c.failed}</td>
                <td className="px-4 py-2">{fmtMs(c.avgProcessingMs)}</td>
              </tr>
            ))}
            {reports.data?.clients.length === 0 && (
              <tr><td colSpan={5} className="px-4 py-6 text-center text-slate-500">No transactions yet. Submit an invoice to see data here.</td></tr>
            )}
          </tbody>
        </table>
      </section>
    </div>
  );
}
