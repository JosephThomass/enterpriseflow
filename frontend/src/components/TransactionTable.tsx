"use client";

import Link from "next/link";
import type { TxSummary } from "@/lib/types";
import { fmtDateTime, fmtMs } from "@/lib/format";
import StatusBadge from "./StatusBadge";

/** Shared table for monitoring, failed and dead-letter pages. */
export default function TransactionTable({ rows, selectable, selected, onToggle, showFailure = false }: {
  rows: TxSummary[];
  selectable?: boolean;
  selected?: Set<string>;
  onToggle?: (id: string) => void;
  showFailure?: boolean;
}) {
  return (
    <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
      <table className="w-full text-sm">
        <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
          <tr>
            {selectable && <th className="px-3 py-2" />}
            <th className="px-3 py-2">Invoice</th>
            <th className="px-3 py-2">Client</th>
            <th className="px-3 py-2">Status</th>
            <th className="px-3 py-2">Submitted</th>
            <th className="px-3 py-2">Duration</th>
            <th className="px-3 py-2">Retries</th>
            {showFailure && <th className="px-3 py-2">Failure</th>}
          </tr>
        </thead>
        <tbody>
          {rows.map((t) => (
            <tr key={t.id} className="border-t border-slate-100 hover:bg-slate-50">
              {selectable && (
                <td className="px-3 py-2">
                  <input type="checkbox" checked={selected?.has(t.id) ?? false} onChange={() => onToggle?.(t.id)} />
                </td>
              )}
              <td className="px-3 py-2">
                <Link href={`/transactions/detail/?id=${t.id}`} className="font-medium text-indigo-700 hover:underline">
                  {t.invoiceNumber}
                </Link>
                <p className="font-mono text-[11px] text-slate-400">{t.id.slice(0, 8)}</p>
              </td>
              <td className="px-3 py-2">{t.clientCode ?? "—"}</td>
              <td className="px-3 py-2"><StatusBadge status={t.status} /></td>
              <td className="px-3 py-2 text-xs">{fmtDateTime(t.submittedAt)}</td>
              <td className="px-3 py-2 text-xs">{fmtMs(t.processingDurationMs)}</td>
              <td className="px-3 py-2 text-center">{t.retryCount}</td>
              {showFailure && (
                <td className="max-w-xs px-3 py-2 text-xs text-red-700">
                  <p className="font-medium">{t.failureCode}</p>
                  <p className="truncate" title={t.failureReason ?? ""}>{t.failureReason}</p>
                </td>
              )}
            </tr>
          ))}
          {rows.length === 0 && (
            <tr><td colSpan={8} className="px-3 py-8 text-center text-slate-500">Nothing here.</td></tr>
          )}
        </tbody>
      </table>
    </div>
  );
}
