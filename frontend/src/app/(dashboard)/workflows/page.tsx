"use client";

import Link from "next/link";
import { useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { fmtDateTime } from "@/lib/format";
import { hasRole, loadSession } from "@/lib/session";
import type { Workflow } from "@/lib/types";
import { useApi } from "@/lib/useApi";

export default function WorkflowsPage() {
  const { data, error, reload } = useApi<Workflow[]>("/api/v1/workflows");
  const [msg, setMsg] = useState<{ kind: "success" | "error"; text: string } | null>(null);
  const canEdit = hasRole(loadSession(), "ADMIN", "MANAGER");

  async function action(wf: Workflow, path: string, text: string) {
    setMsg(null);
    try {
      await api(`/api/v1/workflows/${wf.id}/${path}`, { method: "POST" });
      setMsg({ kind: "success", text });
      void reload();
    } catch (e) {
      setMsg({ kind: "error", text: describeError(e).message });
    }
  }

  return (
    <div className="space-y-4">
      <PageHeader title="Workflows" subtitle="Ordered business rules applied to each invoice. Every change creates a new version."
        actions={canEdit ? <Link href="/workflows/edit/" className="rounded bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-700">New workflow</Link> : undefined} />
      {msg && <Alert kind={msg.kind}>{msg.text}</Alert>}
      {error && <Alert kind="error">{error}</Alert>}
      <div className="grid gap-4 lg:grid-cols-2">
        {data?.map((wf) => (
          <div key={wf.id} className="rounded-lg border border-slate-200 bg-white p-4">
            <div className="flex items-start justify-between gap-2">
              <div>
                <h2 className="font-medium">{wf.name}</h2>
                <p className="text-xs text-slate-500">Version {wf.currentVersion} · updated {fmtDateTime(wf.updatedAt)}</p>
              </div>
              <div className="flex gap-1">
                {wf.isDefault && <span className="rounded bg-indigo-100 px-2 py-0.5 text-xs text-indigo-800">Default</span>}
                <span className={`rounded px-2 py-0.5 text-xs ${wf.active ? "bg-emerald-100 text-emerald-800" : "bg-slate-200 text-slate-600"}`}>{wf.active ? "Active" : "Inactive"}</span>
              </div>
            </div>
            {wf.description && <p className="mt-2 text-sm text-slate-600">{wf.description}</p>}
            <ol className="mt-3 list-decimal space-y-0.5 pl-5 text-sm">
              {wf.definition.rules.map((r, i) => <li key={i}><span className="font-medium">{r.type}</span> <code className="text-xs text-slate-500">{JSON.stringify(r.params)}</code></li>)}
            </ol>
            {wf.definition.disabledValidationRules.length > 0 && (
              <p className="mt-2 text-xs text-slate-500">Skips validation: {wf.definition.disabledValidationRules.join(", ")}</p>
            )}
            <div className="mt-4 flex flex-wrap gap-2 text-sm">
              <Link href={`/workflows/edit/?id=${wf.id}`} className="rounded border border-slate-300 px-2 py-1 hover:bg-slate-50">{canEdit ? "Edit & history" : "View history"}</Link>
              {canEdit && (wf.active
                ? !wf.isDefault && <button onClick={() => void action(wf, "deactivate", `${wf.name} deactivated`)} className="rounded border border-slate-300 px-2 py-1 hover:bg-slate-50">Deactivate</button>
                : <button onClick={() => void action(wf, "activate", `${wf.name} activated`)} className="rounded border border-slate-300 px-2 py-1 hover:bg-slate-50">Activate</button>)}
              {canEdit && wf.active && !wf.isDefault && <button onClick={() => void action(wf, "default", `${wf.name} is now the default`)} className="rounded border border-slate-300 px-2 py-1 hover:bg-slate-50">Make default</button>}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
