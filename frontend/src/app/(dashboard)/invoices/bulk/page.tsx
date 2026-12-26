"use client";

import Link from "next/link";
import { useState } from "react";
import Alert from "@/components/Alert";
import ClientSelect from "@/components/ClientSelect";
import PageHeader from "@/components/PageHeader";
import { API_URL } from "@/lib/api";
import { loadSession } from "@/lib/session";
import type { BatchResult } from "@/lib/types";

export default function BulkUploadPage() {
  const [clientId, setClientId] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [result, setResult] = useState<BatchResult | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function upload(e: React.FormEvent) {
    e.preventDefault();
    if (!file) return;
    setBusy(true);
    setError(null);
    setResult(null);
    const isXml = file.name.toLowerCase().endsWith(".xml");
    const form = new FormData();
    form.append("file", file);
    try {
      const res = await fetch(`${API_URL}/api/v1/invoices/${isXml ? "upload" : "bulk"}?clientId=${clientId}`, {
        method: "POST",
        headers: { Authorization: `Bearer ${loadSession()?.accessToken ?? ""}` },
        body: form,
      });
      const body = await res.json();
      if (!res.ok) {
        setError(`${body.detail ?? res.statusText}${body.code ? ` (${body.code})` : ""}`);
      } else {
        setResult(body as BatchResult);
      }
    } catch {
      setError("Upload failed. Is the API running?");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="max-w-5xl space-y-4">
      <PageHeader title="Bulk upload" subtitle="CSV (one row per line item) or XML (one or many <invoice> elements), up to 5 MB." />
      <div className="rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-600">
        Templates:{" "}
        <a href="/samples/invoices-valid.csv" download className="text-indigo-700 hover:underline">valid CSV</a>{" · "}
        <a href="/samples/invoices-mixed.csv" download className="text-indigo-700 hover:underline">CSV with errors and duplicates</a>{" · "}
        <a href="/samples/invoices.xml" download className="text-indigo-700 hover:underline">XML</a>
      </div>
      <form onSubmit={upload} className="flex flex-wrap items-center gap-3 rounded-lg border border-slate-200 bg-white p-4">
        <ClientSelect value={clientId} onChange={setClientId} />
        <input type="file" accept=".csv,.xml" onChange={(e) => setFile(e.target.files?.[0] ?? null)} className="text-sm" />
        <button type="submit" disabled={busy || !file || !clientId}
          className="rounded bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50">
          {busy ? "Uploading…" : "Upload"}
        </button>
      </form>
      {error && <Alert kind="error">{error}</Alert>}
      {result && (
        <div className="space-y-3">
          <Alert kind={result.rejected.length ? "info" : "success"}>
            Received {result.received} invoice(s): <strong>{result.accepted.length} accepted</strong>, <strong>{result.rejected.length} rejected</strong>.
            Correlation ID <code>{result.correlationId}</code>.{" "}
            <Link href={`/transactions/?correlationId=${result.correlationId}`} className="underline">See these transactions</Link>
          </Alert>
          {result.rejected.length > 0 && (
            <div className="overflow-hidden rounded-lg border border-slate-200 bg-white">
              <table className="w-full text-sm">
                <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500"><tr><th className="px-3 py-2">Row</th><th className="px-3 py-2">Invoice</th><th className="px-3 py-2">Reason</th><th className="px-3 py-2">Details</th></tr></thead>
                <tbody>
                  {result.rejected.map((r, i) => (
                    <tr key={i} className="border-t border-slate-100 align-top">
                      <td className="px-3 py-2">{r.row}</td>
                      <td className="px-3 py-2">{r.invoiceNumber ?? "—"}</td>
                      <td className="px-3 py-2 text-red-700">{r.code}</td>
                      <td className="px-3 py-2 text-xs">{r.errors.map((e, j) => <p key={j}>{e.field && <code>{e.field}: </code>}{e.message}</p>)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
