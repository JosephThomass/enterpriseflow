"use client";

import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { Bar, BarChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import Alert from "@/components/Alert";
import ClientSelect from "@/components/ClientSelect";
import PageHeader from "@/components/PageHeader";
import StatusBadge from "@/components/StatusBadge";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { fmtDateTime } from "@/lib/format";
import { hasRole, loadSession } from "@/lib/session";
import { useApi } from "@/lib/useApi";

type Key = { id: string; name: string; prefix: string; status: string; createdAt: string; lastUsedAt: string | null; expiresAt: string | null; revokedAt: string | null };
type Issued = { key: Key; apiKey: string };
type Usage = { day: string; requests: number; errors: number; avgLatencyMs: number };

function ApiKeys() {
  const [clientId, setClientId] = useState(useSearchParams().get("clientId") ?? "");
  const keys = useApi<Key[]>(clientId ? `/api/v1/clients/${clientId}/api-keys` : null);
  const usage = useApi<Usage[]>(clientId ? `/api/v1/clients/${clientId}/usage` : null);
  const [name, setName] = useState("");
  const [issued, setIssued] = useState<string | null>(null);
  const [msg, setMsg] = useState<{ kind: "success" | "error"; text: string } | null>(null);
  const canEdit = hasRole(loadSession(), "ADMIN", "MANAGER");

  async function run(fn: () => Promise<Issued | void>, success: string) {
    setMsg(null);
    setIssued(null);
    try {
      const r = await fn();
      if (r && "apiKey" in r) setIssued(r.apiKey);
      setMsg({ kind: "success", text: success });
      void keys.reload();
    } catch (e) {
      setMsg({ kind: "error", text: describeError(e).message });
    }
  }

  return (
    <div className="space-y-4">
      <PageHeader title="API keys" subtitle="Client systems authenticate with the X-API-Key header. Keys are stored hashed and shown only once." />
      <ClientSelect value={clientId} onChange={(v) => { setIssued(null); setClientId(v); }} />
      {msg && <Alert kind={msg.kind}>{msg.text}</Alert>}
      {issued && (
        <Alert kind="info">
          <p className="font-medium">Copy this key now. It will not be shown again.</p>
          <div className="mt-1 flex items-center gap-2">
            <code className="break-all rounded bg-white px-2 py-1 text-xs">{issued}</code>
            <button onClick={() => void navigator.clipboard.writeText(issued)} className="rounded border border-indigo-300 px-2 py-0.5 text-xs">Copy</button>
          </div>
          <p className="mt-2 text-xs">Try it: <code>curl -H &quot;X-API-Key: {issued.slice(0, 18)}…&quot; http://localhost:8080/api/v1/transactions</code></p>
        </Alert>
      )}
      {clientId && canEdit && (
        <form onSubmit={(e) => { e.preventDefault(); void run(() => api<Issued>(`/api/v1/clients/${clientId}/api-keys`, { method: "POST", body: { name } }), "Key created."); setName(""); }}
          className="flex gap-2">
          <input required placeholder="Key name, e.g. ERP production" value={name} onChange={(e) => setName(e.target.value)} className="w-72 rounded border border-slate-300 px-3 py-2 text-sm" />
          <button className="rounded bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-700">Generate key</button>
        </form>
      )}
      {keys.error && <Alert kind="error">{keys.error}</Alert>}
      {clientId && (
        <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
          <table className="w-full text-sm">
            <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500"><tr><th className="px-3 py-2">Name</th><th className="px-3 py-2">Prefix</th><th className="px-3 py-2">Status</th><th className="px-3 py-2">Created</th><th className="px-3 py-2">Last used</th><th className="px-3 py-2" /></tr></thead>
            <tbody>
              {keys.data?.map((k) => (
                <tr key={k.id} className="border-t border-slate-100">
                  <td className="px-3 py-2 font-medium">{k.name}</td>
                  <td className="px-3 py-2"><code className="text-xs">ef_live_{k.prefix}_…</code></td>
                  <td className="px-3 py-2"><StatusBadge status={k.status} /></td>
                  <td className="px-3 py-2 text-xs">{fmtDateTime(k.createdAt)}</td>
                  <td className="px-3 py-2 text-xs">{fmtDateTime(k.lastUsedAt)}</td>
                  <td className="space-x-2 whitespace-nowrap px-3 py-2 text-right text-xs">
                    {canEdit && k.status === "ACTIVE" && <>
                      <button onClick={() => void run(() => api<Issued>(`/api/v1/api-keys/${k.id}/regenerate`, { method: "POST" }), "Key regenerated; the old one is revoked.")} className="text-indigo-700 hover:underline">Regenerate</button>
                      <button onClick={() => window.confirm(`Revoke ${k.name}? Calls using it will fail.`) && void run(() => api(`/api/v1/api-keys/${k.id}`, { method: "DELETE" }), "Key revoked.")} className="text-red-600 hover:underline">Revoke</button>
                    </>}
                  </td>
                </tr>
              ))}
              {keys.data?.length === 0 && <tr><td colSpan={6} className="px-3 py-6 text-center text-slate-500">No keys for this client yet.</td></tr>}
            </tbody>
          </table>
        </div>
      )}
      {clientId && (
        <section className="rounded-lg border border-slate-200 bg-white p-4">
          <h2 className="mb-2 font-medium">API usage, last 30 days</h2>
          {usage.data && usage.data.length === 0 ? <p className="text-sm text-slate-500">No API-key requests yet.</p> : (
            <div className="h-56">
              <ResponsiveContainer>
                <BarChart data={usage.data ?? []}>
                  <XAxis dataKey="day" fontSize={11} />
                  <YAxis allowDecimals={false} fontSize={11} />
                  <Tooltip />
                  <Bar dataKey="requests" fill="#4f46e5" />
                  <Bar dataKey="errors" fill="#dc2626" />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </section>
      )}
    </div>
  );
}

export default function ApiKeysPage() {
  return <Suspense fallback={null}><ApiKeys /></Suspense>;
}
