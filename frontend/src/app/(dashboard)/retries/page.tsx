"use client";

import Link from "next/link";
import { useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import Pagination from "@/components/Pagination";
import TransactionTable from "@/components/TransactionTable";
import type { Page } from "@/lib/api";
import { fmtDateTime } from "@/lib/format";
import type { TxSummary } from "@/lib/types";
import { useApi } from "@/lib/useApi";

type Retry = { id: string; transactionId: string; invoiceNumber: string | null; attemptNumber: number; trigger: string; outcome: string; errorMessage: string | null; scheduledAt: string | null; executedAt: string };

export default function RetriesPage() {
  const [trigger, setTrigger] = useState("");
  const [page, setPage] = useState(0);
  const scheduled = useApi<Page<TxSummary>>("/api/v1/transactions?status=RETRY_SCHEDULED&size=50");
  const history = useApi<Page<Retry>>(`/api/v1/transactions/retries?page=${page}&size=20${trigger ? `&trigger=${trigger}` : ""}`);

  return (
    <div className="space-y-6">
      <PageHeader title="Retry management" subtitle="Automatic retries use exponential backoff; manual retries are started from a transaction's page."
        actions={<button onClick={() => { void scheduled.reload(); void history.reload(); }} className="rounded border border-slate-300 px-3 py-2 text-sm hover:bg-slate-50">Refresh</button>} />
      <section className="space-y-2">
        <h2 className="font-medium">Waiting for retry</h2>
        {scheduled.error && <Alert kind="error">{scheduled.error}</Alert>}
        <TransactionTable rows={scheduled.data?.content ?? []} showFailure />
      </section>
      <section className="space-y-2">
        <div className="flex items-center justify-between">
          <h2 className="font-medium">Retry history</h2>
          <select value={trigger} onChange={(e) => { setPage(0); setTrigger(e.target.value); }} className="rounded border border-slate-300 bg-white px-3 py-1.5 text-sm">
            <option value="">All triggers</option>
            <option value="AUTOMATIC">Automatic</option>
            <option value="MANUAL">Manual</option>
            <option value="DLQ_REPROCESS">DLQ reprocess</option>
          </select>
        </div>
        {history.error && <Alert kind="error">{history.error}</Alert>}
        <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
          <table className="w-full text-sm">
            <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500"><tr><th className="px-3 py-2">Invoice</th><th className="px-3 py-2">Attempt</th><th className="px-3 py-2">Trigger</th><th className="px-3 py-2">Outcome</th><th className="px-3 py-2">When</th><th className="px-3 py-2">Error</th></tr></thead>
            <tbody>
              {history.data?.content.map((r) => (
                <tr key={r.id} className="border-t border-slate-100">
                  <td className="px-3 py-2"><Link href={`/transactions/detail/?id=${r.transactionId}`} className="text-indigo-700 hover:underline">{r.invoiceNumber ?? r.transactionId.slice(0, 8)}</Link></td>
                  <td className="px-3 py-2">{r.attemptNumber}</td>
                  <td className="px-3 py-2">{r.trigger}</td>
                  <td className="px-3 py-2">{r.outcome}</td>
                  <td className="px-3 py-2 text-xs">{fmtDateTime(r.executedAt)}</td>
                  <td className="max-w-sm truncate px-3 py-2 text-xs" title={r.errorMessage ?? ""}>{r.errorMessage}</td>
                </tr>
              ))}
              {history.data?.content.length === 0 && <tr><td colSpan={6} className="px-3 py-6 text-center text-slate-500">No retries yet.</td></tr>}
            </tbody>
          </table>
        </div>
        {history.data && <Pagination page={page} totalPages={history.data.totalPages} totalElements={history.data.totalElements} onChange={setPage} />}
      </section>
    </div>
  );
}
