"use client";

import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import StatusBadge from "@/components/StatusBadge";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { fmtDateTime, fmtMoney, fmtMs } from "@/lib/format";
import { hasRole, loadSession } from "@/lib/session";
import type { TxSummary } from "@/lib/types";
import { useApi } from "@/lib/useApi";

type Detail = {
  transaction: TxSummary;
  workflowName: string | null;
  workflowVersion: number | null;
  nextAttemptAt: string | null;
  processingStartedAt: string | null;
  invoice: { id: string; sourceFormat: string; supplierName: string; supplierTaxId: string; customerName: string; currency: string; totalAmount: number; rawFileUri: string | null };
  validationResults: { source: string; code: string; field: string | null; message: string | null; rejectedValue: string | null; severity: string; passed: boolean }[];
  retryAttempts: { id: string; attemptNumber: number; trigger: string; outcome: string; errorMessage: string | null; scheduledAt: string | null; executedAt: string }[];
};
type Event = { eventType: string; fromStatus: string | null; toStatus: string | null; details: string | null; actor: string | null; occurredAt: string };

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return <div className="flex justify-between gap-4 border-b border-slate-100 py-1.5 text-sm"><span className="text-slate-500">{label}</span><span className="text-right">{children}</span></div>;
}

function TransactionDetail() {
  const id = useSearchParams().get("id") ?? "";
  const detail = useApi<Detail>(id ? `/api/v1/transactions/${id}` : null);
  const history = useApi<Event[]>(id ? `/api/v1/transactions/${id}/history` : null);
  const [msg, setMsg] = useState<{ kind: "success" | "error"; text: string } | null>(null);
  const canRetry = hasRole(loadSession(), "ADMIN", "MANAGER");

  async function retry() {
    setMsg(null);
    try {
      await api(`/api/v1/transactions/${id}/retry`, { method: "POST" });
      setMsg({ kind: "success", text: "Queued for reprocessing." });
      setTimeout(() => { void detail.reload(); void history.reload(); }, 1500);
    } catch (e) {
      setMsg({ kind: "error", text: describeError(e).message });
    }
  }

  if (!id) return <Alert kind="error">No transaction id in the address.</Alert>;
  if (detail.error) return <Alert kind="error">{detail.error}</Alert>;
  const d = detail.data;
  if (!d) return <p className="text-sm text-slate-500">Loading…</p>;
  const t = d.transaction;
  const retryable = t.status === "FAILED" || t.status === "DEAD_LETTER";

  return (
    <div className="space-y-5">
      <PageHeader title={`Transaction ${t.invoiceNumber}`} subtitle={t.id}
        actions={<>
          <button onClick={() => { void detail.reload(); void history.reload(); }} className="rounded border border-slate-300 px-3 py-2 text-sm hover:bg-slate-50">Refresh</button>
          {retryable && canRetry && <button onClick={() => void retry()} className="rounded bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-700">Retry</button>}
        </>} />
      {msg && <Alert kind={msg.kind}>{msg.text}</Alert>}
      {t.failureReason && <Alert kind="error"><strong>{t.failureCode}</strong>: {t.failureReason}</Alert>}

      <div className="grid gap-5 lg:grid-cols-2">
        <section className="rounded-lg border border-slate-200 bg-white p-4">
          <h2 className="mb-2 font-medium">Transaction</h2>
          <Row label="Status"><StatusBadge status={t.status} /></Row>
          <Row label="Client">{t.clientCode}</Row>
          <Row label="Correlation ID"><code className="text-xs">{t.correlationId}</code></Row>
          <Row label="Submitted">{fmtDateTime(t.submittedAt)}</Row>
          <Row label="Processing started">{fmtDateTime(d.processingStartedAt)}</Row>
          <Row label="Processed">{fmtDateTime(t.processedAt)}</Row>
          <Row label="Duration">{fmtMs(t.processingDurationMs)}</Row>
          <Row label="Retry count">{t.retryCount}</Row>
          {d.nextAttemptAt && <Row label="Next attempt">{fmtDateTime(d.nextAttemptAt)}</Row>}
          <Row label="Workflow">{d.workflowName ? `${d.workflowName} (v${d.workflowVersion})` : "—"}</Row>
        </section>
        <section className="rounded-lg border border-slate-200 bg-white p-4">
          <h2 className="mb-2 font-medium">Invoice</h2>
          <Row label="Source format">{d.invoice.sourceFormat}</Row>
          <Row label="Supplier">{d.invoice.supplierName} <span className="text-xs text-slate-500">{d.invoice.supplierTaxId}</span></Row>
          <Row label="Customer">{d.invoice.customerName}</Row>
          <Row label="Total">{fmtMoney(d.invoice.totalAmount, d.invoice.currency)}</Row>
          <Row label="Raw file">{d.invoice.rawFileUri ? <code className="break-all text-xs">{d.invoice.rawFileUri}</code> : "—"}</Row>
        </section>
      </div>

      <section className="rounded-lg border border-slate-200 bg-white">
        <h2 className="border-b border-slate-200 px-4 py-3 font-medium">Validation and rule results</h2>
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500"><tr><th className="px-4 py-2">Result</th><th className="px-4 py-2">Check</th><th className="px-4 py-2">Field</th><th className="px-4 py-2">Message</th></tr></thead>
          <tbody>
            {d.validationResults.map((r, i) => (
              <tr key={i} className="border-t border-slate-100">
                <td className="px-4 py-2">{r.passed ? <span className="text-emerald-700">✓ pass</span> : <span className={r.severity === "ERROR" ? "text-red-700" : "text-amber-700"}>✗ {r.severity.toLowerCase()}</span>}</td>
                <td className="px-4 py-2"><span className="mr-1 rounded bg-slate-100 px-1 text-[10px]">{r.source === "WORKFLOW" ? "rule" : "validation"}</span>{r.code}</td>
                <td className="px-4 py-2"><code className="text-xs">{r.field ?? ""}</code></td>
                <td className="px-4 py-2 text-xs">{r.message}{r.rejectedValue && <span className="text-slate-500"> (got {r.rejectedValue})</span>}</td>
              </tr>
            ))}
            {d.validationResults.length === 0 && <tr><td colSpan={4} className="px-4 py-6 text-center text-slate-500">Not processed yet.</td></tr>}
          </tbody>
        </table>
      </section>

      <div className="grid gap-5 lg:grid-cols-2">
        <section className="rounded-lg border border-slate-200 bg-white p-4">
          <h2 className="mb-3 font-medium">History</h2>
          <ol className="space-y-3 border-l border-slate-200 pl-4">
            {history.data?.map((e, i) => (
              <li key={i} className="text-sm">
                <p className="font-medium">{e.eventType.replaceAll("_", " ").toLowerCase()} {e.toStatus && <StatusBadge status={e.toStatus} />}</p>
                <p className="text-xs text-slate-500">{fmtDateTime(e.occurredAt)}{e.actor && ` · ${e.actor}`}</p>
                {e.details && <p className="text-xs text-slate-600">{e.details}</p>}
              </li>
            ))}
          </ol>
        </section>
        <section className="rounded-lg border border-slate-200 bg-white p-4">
          <h2 className="mb-3 font-medium">Retry attempts</h2>
          {d.retryAttempts.length === 0 ? <p className="text-sm text-slate-500">No retries.</p> : (
            <table className="w-full text-xs">
              <thead className="text-left text-slate-500"><tr><th>#</th><th>Trigger</th><th>Outcome</th><th>When</th><th>Error</th></tr></thead>
              <tbody>
                {d.retryAttempts.map((r) => (
                  <tr key={r.id} className="border-t border-slate-100"><td className="py-1">{r.attemptNumber}</td><td>{r.trigger}</td><td>{r.outcome}</td><td>{fmtDateTime(r.executedAt)}</td><td className="max-w-[12rem] truncate" title={r.errorMessage ?? ""}>{r.errorMessage}</td></tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      </div>
    </div>
  );
}

export default function TransactionDetailPage() {
  return <Suspense fallback={null}><TransactionDetail /></Suspense>;
}
