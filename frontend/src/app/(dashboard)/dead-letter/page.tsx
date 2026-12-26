"use client";

import { useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import Pagination from "@/components/Pagination";
import TransactionTable from "@/components/TransactionTable";
import { api, type Page } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { hasRole, loadSession } from "@/lib/session";
import type { TxSummary } from "@/lib/types";
import { useApi } from "@/lib/useApi";

export default function DeadLetterPage() {
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [msg, setMsg] = useState<{ kind: "success" | "error"; text: string } | null>(null);
  const { data, error, reload } = useApi<Page<TxSummary>>(`/api/v1/transactions/dead-letter?page=${page}&size=20`);
  const canReprocess = hasRole(loadSession(), "ADMIN", "MANAGER");

  const toggle = (id: string) => {
    const next = new Set(selected);
    if (next.has(id)) next.delete(id); else next.add(id);
    setSelected(next);
  };

  async function reprocess() {
    setMsg(null);
    try {
      const r = await api<{ queued: string[]; skipped: string[] }>("/api/v1/transactions/dead-letter/reprocess",
        { method: "POST", body: { transactionIds: [...selected] } });
      setMsg({ kind: "success", text: `${r.queued.length} queued for reprocessing${r.skipped.length ? `, ${r.skipped.length} skipped` : ""}.` });
      setSelected(new Set());
      void reload();
    } catch (e) {
      setMsg({ kind: "error", text: describeError(e).message });
    }
  }

  return (
    <div className="space-y-4">
      <PageHeader title="Dead-letter queue" subtitle="Transactions that failed transiently more times than the retry budget allows."
        actions={canReprocess ? (
          <>
            <button disabled={!data?.content.length} onClick={() => setSelected(new Set(data?.content.map((t) => t.id)))}
              className="rounded border border-slate-300 px-3 py-2 text-sm hover:bg-slate-50 disabled:opacity-40">Select page</button>
            <button disabled={selected.size === 0} onClick={() => void reprocess()}
              className="rounded bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-700 disabled:opacity-40">Reprocess {selected.size || ""}</button>
          </>
        ) : undefined} />
      {msg && <Alert kind={msg.kind}>{msg.text}</Alert>}
      {error && <Alert kind="error">{error}</Alert>}
      <TransactionTable rows={data?.content ?? []} showFailure selectable={canReprocess} selected={selected} onToggle={toggle} />
      {data && <Pagination page={page} totalPages={data.totalPages} totalElements={data.totalElements} onChange={setPage} />}
    </div>
  );
}
