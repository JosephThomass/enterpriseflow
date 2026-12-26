"use client";

import Link from "next/link";
import { useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import Pagination from "@/components/Pagination";
import StatusBadge from "@/components/StatusBadge";
import { api, type Page } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { fmtMoney, query } from "@/lib/format";
import { hasRole, loadSession } from "@/lib/session";
import type { Client, Workflow } from "@/lib/types";
import { useApi } from "@/lib/useApi";

const PERMISSIONS = ["INVOICE_SUBMIT", "INVOICE_READ", "TRANSACTION_READ", "BULK_UPLOAD"];
type Form = { id?: string; version?: number; name: string; code: string; contactEmail: string; permissions: string[]; maxInvoiceAmount: string; dailyTransactionLimit: string; rateLimitPerMinute: string; defaultWorkflowId: string; status: string };
const blank: Form = { name: "", code: "", contactEmail: "", permissions: [...PERMISSIONS], maxInvoiceAmount: "", dailyTransactionLimit: "", rateLimitPerMinute: "60", defaultWorkflowId: "", status: "ACTIVE" };

export default function ClientsPage() {
  const session = loadSession();
  const canEdit = hasRole(session, "ADMIN", "MANAGER");
  const canDelete = hasRole(session, "ADMIN");
  const [q, setQ] = useState("");
  const [page, setPage] = useState(0);
  const { data, error, reload } = useApi<Page<Client>>(`/api/v1/clients${query({ q, page, size: 20 })}`);
  const workflows = useApi<Workflow[]>("/api/v1/workflows");
  const [form, setForm] = useState<Form | null>(null);
  const [msg, setMsg] = useState<{ kind: "success" | "error"; text: string } | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const open = (c?: Client) => {
    setFieldErrors({});
    setForm(c ? {
      id: c.id, version: c.version, name: c.name, code: c.code, contactEmail: c.contactEmail ?? "", permissions: c.permissions,
      maxInvoiceAmount: c.maxInvoiceAmount?.toString() ?? "", dailyTransactionLimit: c.dailyTransactionLimit?.toString() ?? "",
      rateLimitPerMinute: String(c.rateLimitPerMinute), defaultWorkflowId: c.defaultWorkflowId ?? "", status: c.status,
    } : { ...blank });
  };

  async function save(e: React.FormEvent) {
    e.preventDefault();
    if (!form) return;
    setMsg(null);
    setFieldErrors({});
    const body = {
      name: form.name, code: form.code, contactEmail: form.contactEmail || null, permissions: form.permissions,
      maxInvoiceAmount: form.maxInvoiceAmount ? Number(form.maxInvoiceAmount) : null,
      dailyTransactionLimit: form.dailyTransactionLimit ? Number(form.dailyTransactionLimit) : null,
      rateLimitPerMinute: Number(form.rateLimitPerMinute), defaultWorkflowId: form.defaultWorkflowId || null,
      status: form.status, version: form.version,
    };
    try {
      await api(form.id ? `/api/v1/clients/${form.id}` : "/api/v1/clients", { method: form.id ? "PUT" : "POST", body });
      setMsg({ kind: "success", text: `Client ${form.code} saved.` });
      setForm(null);
      void reload();
    } catch (err) {
      const d = describeError(err);
      setMsg({ kind: "error", text: d.message });
      setFieldErrors(d.fields);
    }
  }

  async function remove(c: Client) {
    if (!window.confirm(`Delete client ${c.code}? Its API keys are revoked. Invoices and history are kept.`)) return;
    try {
      await api(`/api/v1/clients/${c.id}`, { method: "DELETE" });
      setMsg({ kind: "success", text: `Client ${c.code} deleted.` });
      void reload();
    } catch (err) {
      setMsg({ kind: "error", text: describeError(err).message });
    }
  }

  const box = "mt-1 w-full rounded border border-slate-300 px-2 py-1.5 text-sm";
  const set = (k: keyof Form) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => form && setForm({ ...form, [k]: e.target.value });

  return (
    <div className="space-y-4">
      <PageHeader title="Business clients" subtitle="Organisations that send invoices through the API."
        actions={canEdit ? <button onClick={() => open()} className="rounded bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-700">New client</button> : undefined} />
      {msg && <Alert kind={msg.kind}>{msg.text}</Alert>}
      {error && <Alert kind="error">{error}</Alert>}

      {form && (
        <form onSubmit={save} className="grid gap-3 rounded-lg border border-indigo-200 bg-white p-4 md:grid-cols-3">
          <h2 className="font-medium md:col-span-3">{form.id ? `Edit ${form.code}` : "New client"}</h2>
          <label className="text-sm">Name<input required value={form.name} onChange={set("name")} className={box} />{fieldErrors.name && <span className="text-xs text-red-600">{fieldErrors.name}</span>}</label>
          <label className="text-sm">Code<input required disabled={!!form.id} value={form.code} onChange={set("code")} className={box} />{fieldErrors.code && <span className="text-xs text-red-600">{fieldErrors.code}</span>}</label>
          <label className="text-sm">Contact email<input type="email" value={form.contactEmail} onChange={set("contactEmail")} className={box} /></label>
          <label className="text-sm">Max invoice amount<input type="number" step="0.01" value={form.maxInvoiceAmount} onChange={set("maxInvoiceAmount")} placeholder="No limit" className={box} /></label>
          <label className="text-sm">Daily transaction limit<input type="number" value={form.dailyTransactionLimit} onChange={set("dailyTransactionLimit")} placeholder="No limit" className={box} /></label>
          <label className="text-sm">Requests per minute<input type="number" required value={form.rateLimitPerMinute} onChange={set("rateLimitPerMinute")} className={box} /></label>
          <label className="text-sm">Workflow
            <select value={form.defaultWorkflowId} onChange={set("defaultWorkflowId")} className={box}>
              <option value="">Use the default workflow</option>
              {workflows.data?.filter((w) => w.active).map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
            </select>
          </label>
          {form.id && <label className="text-sm">Status
            <select value={form.status} onChange={set("status")} className={box}><option>ACTIVE</option><option>SUSPENDED</option></select>
          </label>}
          <fieldset className="text-sm md:col-span-3">
            <legend className="mb-1">API permissions</legend>
            <div className="flex flex-wrap gap-4">
              {PERMISSIONS.map((p) => (
                <label key={p} className="flex items-center gap-1 text-xs">
                  <input type="checkbox" checked={form.permissions.includes(p)}
                    onChange={() => setForm({ ...form, permissions: form.permissions.includes(p) ? form.permissions.filter((x) => x !== p) : [...form.permissions, p] })} />
                  {p}
                </label>
              ))}
            </div>
          </fieldset>
          <div className="flex gap-2 md:col-span-3">
            <button type="submit" className="rounded bg-indigo-600 px-3 py-1.5 text-sm text-white">Save</button>
            <button type="button" onClick={() => setForm(null)} className="rounded border border-slate-300 px-3 py-1.5 text-sm">Cancel</button>
          </div>
        </form>
      )}

      <input placeholder="Search name or code" value={q} onChange={(e) => { setPage(0); setQ(e.target.value); }} className="w-72 rounded border border-slate-300 px-3 py-2 text-sm" />
      <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500"><tr><th className="px-3 py-2">Client</th><th className="px-3 py-2">Status</th><th className="px-3 py-2">Permissions</th><th className="px-3 py-2">Limits</th><th className="px-3 py-2" /></tr></thead>
          <tbody>
            {data?.content.map((c) => (
              <tr key={c.id} className="border-t border-slate-100">
                <td className="px-3 py-2"><p className="font-medium">{c.code}</p><p className="text-xs text-slate-500">{c.name}</p></td>
                <td className="px-3 py-2"><StatusBadge status={c.status} /></td>
                <td className="px-3 py-2 text-xs">{c.permissions.join(", ") || "none"}</td>
                <td className="px-3 py-2 text-xs">max {fmtMoney(c.maxInvoiceAmount)} · {c.dailyTransactionLimit ?? "∞"}/day · {c.rateLimitPerMinute}/min</td>
                <td className="space-x-2 whitespace-nowrap px-3 py-2 text-right text-xs">
                  <Link href={`/api-keys/?clientId=${c.id}`} className="text-indigo-700 hover:underline">API keys</Link>
                  {canEdit && <button onClick={() => open(c)} className="text-indigo-700 hover:underline">Edit</button>}
                  {canDelete && <button onClick={() => void remove(c)} className="text-red-600 hover:underline">Delete</button>}
                </td>
              </tr>
            ))}
            {data?.content.length === 0 && <tr><td colSpan={5} className="px-3 py-8 text-center text-slate-500">No clients yet. Create one to start submitting invoices.</td></tr>}
          </tbody>
        </table>
      </div>
      {data && <Pagination page={page} totalPages={data.totalPages} totalElements={data.totalElements} onChange={setPage} />}
    </div>
  );
}
