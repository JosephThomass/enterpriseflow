"use client";

import Link from "next/link";
import { useState } from "react";
import Alert from "@/components/Alert";
import ClientSelect from "@/components/ClientSelect";
import PageHeader from "@/components/PageHeader";
import Pagination from "@/components/Pagination";
import { API_URL, type Page } from "@/lib/api";
import { fmtDate, fmtDateTime, fmtMoney, query } from "@/lib/format";
import { loadSession } from "@/lib/session";
import { useApi } from "@/lib/useApi";

type Row = { id: string; invoiceNumber: string; sourceFormat: string; supplierName: string; customerName: string; invoiceDate: string; currency: string; totalAmount: number; createdAt: string };

export default function InvoicesPage() {
  const [clientId, setClientId] = useState("");
  const [invoiceNumber, setInvoiceNumber] = useState("");
  const [page, setPage] = useState(0);
  const { data, error } = useApi<Page<Row>>(`/api/v1/invoices${query({ clientId, invoiceNumber, page, size: 20 })}`);

  async function downloadXml(id: string, number: string) {
    const res = await fetch(`${API_URL}/api/v1/invoices/${id}?format=xml`, {
      headers: { Authorization: `Bearer ${loadSession()?.accessToken ?? ""}` },
    });
    const blob = await res.blob();
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = `${number}.xml`;
    a.click();
    URL.revokeObjectURL(a.href);
  }

  return (
    <div className="space-y-4">
      <PageHeader title="Invoices" subtitle="Every invoice received, in its normalized form."
        actions={<>
          <Link href="/invoices/new/" className="rounded bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-700">Submit invoice</Link>
          <Link href="/invoices/bulk/" className="rounded border border-slate-300 px-3 py-2 text-sm hover:bg-slate-50">Bulk upload</Link>
        </>} />
      <div className="flex gap-2">
        <ClientSelect value={clientId} onChange={(v) => { setPage(0); setClientId(v); }} allowAll />
        <input placeholder="Invoice number" value={invoiceNumber} onChange={(e) => { setPage(0); setInvoiceNumber(e.target.value); }}
          className="rounded border border-slate-300 px-3 py-2 text-sm" />
      </div>
      {error && <Alert kind="error">{error}</Alert>}
      <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
            <tr><th className="px-3 py-2">Invoice</th><th className="px-3 py-2">Supplier</th><th className="px-3 py-2">Customer</th><th className="px-3 py-2">Date</th><th className="px-3 py-2 text-right">Total</th><th className="px-3 py-2">Source</th><th className="px-3 py-2">Received</th><th className="px-3 py-2" /></tr>
          </thead>
          <tbody>
            {data?.content.map((i) => (
              <tr key={i.id} className="border-t border-slate-100">
                <td className="px-3 py-2 font-medium">{i.invoiceNumber}</td>
                <td className="px-3 py-2">{i.supplierName}</td>
                <td className="px-3 py-2">{i.customerName}</td>
                <td className="px-3 py-2">{fmtDate(i.invoiceDate)}</td>
                <td className="px-3 py-2 text-right">{fmtMoney(i.totalAmount, i.currency)}</td>
                <td className="px-3 py-2"><span className="rounded bg-slate-100 px-1.5 text-xs">{i.sourceFormat}</span></td>
                <td className="px-3 py-2 text-xs">{fmtDateTime(i.createdAt)}</td>
                <td className="px-3 py-2 text-right">
                  <button onClick={() => void downloadXml(i.id, i.invoiceNumber)} className="text-xs text-indigo-700 hover:underline">XML</button>
                </td>
              </tr>
            ))}
            {data?.content.length === 0 && <tr><td colSpan={8} className="px-3 py-8 text-center text-slate-500">No invoices yet.</td></tr>}
          </tbody>
        </table>
      </div>
      {data && <Pagination page={page} totalPages={data.totalPages} totalElements={data.totalElements} onChange={setPage} />}
    </div>
  );
}
