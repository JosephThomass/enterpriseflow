"use client";

import Link from "next/link";
import { useMemo, useState } from "react";
import Alert from "@/components/Alert";
import ClientSelect from "@/components/ClientSelect";
import PageHeader from "@/components/PageHeader";
import { api, ApiError } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { isoDay } from "@/lib/format";
import type { SubmissionAccepted } from "@/lib/types";

type Line = { description: string; quantity: string; unitPrice: string; taxRate: string };

const emptyLine = (): Line => ({ description: "", quantity: "1", unitPrice: "0", taxRate: "18" });
const round2 = (n: number) => Math.round(n * 100) / 100;

export default function SubmitInvoicePage() {
  const [clientId, setClientId] = useState("");
  const [head, setHead] = useState({
    invoiceNumber: `INV-${new Date().getFullYear()}-${Math.floor(Math.random() * 900000 + 100000)}`,
    invoiceDate: isoDay(0), dueDate: isoDay(-30), currency: "INR",
    supplierName: "", supplierTaxId: "", supplierEmail: "", customerName: "", customerTaxId: "",
  });
  const [lines, setLines] = useState<Line[]>([emptyLine()]);
  const [override, setOverride] = useState<{ subtotal?: string; taxAmount?: string; totalAmount?: string }>({});
  const [result, setResult] = useState<SubmissionAccepted | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  const computed = useMemo(() => {
    const subtotal = round2(lines.reduce((s, l) => s + Number(l.quantity || 0) * Number(l.unitPrice || 0), 0));
    const tax = round2(lines.reduce((s, l) => s + Number(l.quantity || 0) * Number(l.unitPrice || 0) * Number(l.taxRate || 0) / 100, 0));
    return { subtotal, tax, total: round2(subtotal + tax) };
  }, [lines]);

  const setH = (k: keyof typeof head) => (e: React.ChangeEvent<HTMLInputElement>) => setHead({ ...head, [k]: e.target.value });
  const setLine = (i: number, k: keyof Line, v: string) => setLines(lines.map((l, j) => (j === i ? { ...l, [k]: v } : l)));

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    setResult(null);
    const body = {
      invoiceNumber: head.invoiceNumber,
      invoiceDate: head.invoiceDate,
      dueDate: head.dueDate,
      currency: head.currency,
      supplier: { name: head.supplierName, taxId: head.supplierTaxId || null, email: head.supplierEmail || null },
      customer: { name: head.customerName, taxId: head.customerTaxId || null },
      lineItems: lines.map((l) => ({ description: l.description, quantity: Number(l.quantity), unitPrice: Number(l.unitPrice), taxRate: Number(l.taxRate) })),
      subtotal: Number(override.subtotal ?? computed.subtotal),
      taxAmount: Number(override.taxAmount ?? computed.tax),
      totalAmount: Number(override.totalAmount ?? computed.total),
    };
    try {
      setResult(await api<SubmissionAccepted>(`/api/v1/invoices?clientId=${clientId}`, { method: "POST", body }));
    } catch (err) {
      const d = describeError(err);
      setError(err instanceof ApiError && err.status === 409 ? `Duplicate: ${d.message}` : d.message);
      setFieldErrors(d.fields);
    } finally {
      setBusy(false);
    }
  }

  const input = "mt-1 w-full rounded border border-slate-300 px-2 py-1.5 text-sm";
  const field = (label: string, k: keyof typeof head, type = "text") => (
    <label key={k} className="block text-sm">
      <span className="text-slate-600">{label}</span>
      <input type={type} value={head[k]} onChange={setH(k)} className={input} />
      {fieldErrors[k] && <span className="text-xs text-red-600">{fieldErrors[k]}</span>}
    </label>
  );

  return (
    <div className="max-w-5xl space-y-4">
      <PageHeader title="Submit invoice" subtitle="Sends a JSON invoice to POST /api/v1/invoices. Processing is asynchronous." />
      {result && (
        <Alert kind="success">
          Accepted as transaction <code>{result.transactionId.slice(0, 8)}</code> (status {result.status}).{" "}
          <Link href={`/transactions/detail/?id=${result.transactionId}`} className="font-medium underline">Follow its progress</Link>
        </Alert>
      )}
      {error && <Alert kind="error">{error}{Object.keys(fieldErrors).length > 0 && <ul className="mt-1 list-disc pl-5">{Object.entries(fieldErrors).map(([f, m]) => <li key={f}><code>{f}</code>: {m}</li>)}</ul>}</Alert>}

      <form onSubmit={submit} className="space-y-4">
        <section className="grid gap-3 rounded-lg border border-slate-200 bg-white p-4 md:grid-cols-4">
          <label className="block text-sm md:col-span-2">
            <span className="text-slate-600">Client</span>
            <ClientSelect value={clientId} onChange={setClientId} className="mt-1 w-full" />
          </label>
          {field("Invoice number", "invoiceNumber")}
          {field("Currency", "currency")}
          {field("Invoice date", "invoiceDate", "date")}
          {field("Due date", "dueDate", "date")}
        </section>
        <section className="grid gap-3 rounded-lg border border-slate-200 bg-white p-4 md:grid-cols-3">
          {field("Supplier name", "supplierName")}
          {field("Supplier GSTIN / tax ID", "supplierTaxId")}
          {field("Supplier email", "supplierEmail", "email")}
          {field("Customer name", "customerName")}
          {field("Customer tax ID", "customerTaxId")}
        </section>
        <section className="rounded-lg border border-slate-200 bg-white p-4">
          <div className="mb-2 flex items-center justify-between">
            <h2 className="font-medium">Line items</h2>
            <button type="button" onClick={() => setLines([...lines, emptyLine()])} className="rounded border border-slate-300 px-2 py-1 text-xs">Add line</button>
          </div>
          <table className="w-full text-sm">
            <thead className="text-left text-xs text-slate-500"><tr><th>Description</th><th>Qty</th><th>Unit price</th><th>Tax %</th><th className="text-right">Line total</th><th /></tr></thead>
            <tbody>
              {lines.map((l, i) => (
                <tr key={i}>
                  <td className="pr-2"><input value={l.description} onChange={(e) => setLine(i, "description", e.target.value)} className={input} /></td>
                  <td className="w-24 pr-2"><input type="number" step="any" value={l.quantity} onChange={(e) => setLine(i, "quantity", e.target.value)} className={input} /></td>
                  <td className="w-32 pr-2"><input type="number" step="any" value={l.unitPrice} onChange={(e) => setLine(i, "unitPrice", e.target.value)} className={input} /></td>
                  <td className="w-24 pr-2"><input type="number" step="any" value={l.taxRate} onChange={(e) => setLine(i, "taxRate", e.target.value)} className={input} /></td>
                  <td className="w-28 text-right">{round2(Number(l.quantity) * Number(l.unitPrice)).toFixed(2)}</td>
                  <td className="w-16 text-right">{lines.length > 1 && <button type="button" onClick={() => setLines(lines.filter((_, j) => j !== i))} className="text-xs text-red-600">Remove</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="mt-4 grid gap-3 md:grid-cols-3">
            {([["subtotal", "Subtotal", computed.subtotal], ["taxAmount", "Tax amount", computed.tax], ["totalAmount", "Total", computed.total]] as const).map(([k, label, value]) => (
              <label key={k} className="block text-sm">
                <span className="text-slate-600">{label}</span>
                <input type="number" step="0.01" value={override[k] ?? value} onChange={(e) => setOverride({ ...override, [k]: e.target.value })} className={input} />
              </label>
            ))}
          </div>
          <p className="mt-2 text-xs text-slate-500">Totals are calculated from the lines. Change them to try the validation engine (e.g. a wrong total).</p>
        </section>
        <button type="submit" disabled={busy || !clientId} className="rounded bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50">
          {busy ? "Submitting…" : "Submit invoice"}
        </button>
        {!clientId && <span className="ml-3 text-sm text-slate-500">Choose a client first.</span>}
      </form>
    </div>
  );
}
