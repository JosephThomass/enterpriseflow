"use client";

import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import Alert from "@/components/Alert";
import ClientSelect from "@/components/ClientSelect";
import PageHeader from "@/components/PageHeader";
import Pagination from "@/components/Pagination";
import TransactionTable from "@/components/TransactionTable";
import type { Page } from "@/lib/api";
import { query } from "@/lib/format";
import type { TxSummary } from "@/lib/types";
import { useApi } from "@/lib/useApi";

const STATUSES = ["PENDING", "PROCESSING", "SUCCESSFUL", "FAILED", "RETRY_SCHEDULED", "DEAD_LETTER"];

function Monitoring() {
  const params = useSearchParams();
  const [status, setStatus] = useState(params.get("status") ?? "");
  const [clientId, setClientId] = useState("");
  const [invoiceNumber, setInvoiceNumber] = useState("");
  const [correlationId, setCorrelationId] = useState(params.get("correlationId") ?? "");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [page, setPage] = useState(0);
  const path = `/api/v1/transactions${query({
    status, clientId, invoiceNumber, correlationId, page, size: 20,
    from: from ? new Date(from).toISOString() : undefined,
    to: to ? new Date(to).toISOString() : undefined,
  })}`;
  const { data, error, loading, reload } = useApi<Page<TxSummary>>(path);
  const reset = (fn: (v: string) => void) => (v: string) => { setPage(0); fn(v); };

  return (
    <div className="space-y-4">
      <PageHeader title="Transaction monitoring" subtitle="Search every processing transaction. Click an invoice for its full history."
        actions={<button onClick={() => void reload()} className="rounded border border-slate-300 px-3 py-2 text-sm hover:bg-slate-50">{loading ? "Refreshing…" : "Refresh"}</button>} />
      <div className="flex flex-wrap gap-2 text-sm">
        <select value={status} onChange={(e) => reset(setStatus)(e.target.value)} className="rounded border border-slate-300 bg-white px-3 py-2">
          <option value="">All statuses</option>
          {STATUSES.map((s) => <option key={s} value={s}>{s.replace("_", " ")}</option>)}
        </select>
        <ClientSelect value={clientId} onChange={reset(setClientId)} allowAll />
        <input placeholder="Invoice number" value={invoiceNumber} onChange={(e) => reset(setInvoiceNumber)(e.target.value)} className="rounded border border-slate-300 px-3 py-2" />
        <input placeholder="Correlation ID" value={correlationId} onChange={(e) => reset(setCorrelationId)(e.target.value)} className="w-72 rounded border border-slate-300 px-3 py-2 font-mono text-xs" />
        <label className="flex items-center gap-1 text-slate-500">From <input type="datetime-local" value={from} onChange={(e) => reset(setFrom)(e.target.value)} className="rounded border border-slate-300 px-2 py-1.5" /></label>
        <label className="flex items-center gap-1 text-slate-500">To <input type="datetime-local" value={to} onChange={(e) => reset(setTo)(e.target.value)} className="rounded border border-slate-300 px-2 py-1.5" /></label>
      </div>
      {error && <Alert kind="error">{error}</Alert>}
      <TransactionTable rows={data?.content ?? []} showFailure={status === "FAILED" || status === "DEAD_LETTER"} />
      {data && <Pagination page={page} totalPages={data.totalPages} totalElements={data.totalElements} onChange={setPage} />}
    </div>
  );
}

export default function TransactionsPage() {
  return <Suspense fallback={null}><Monitoring /></Suspense>;
}
