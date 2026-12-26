"use client";

import { useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { hasRole, loadSession } from "@/lib/session";
import { useApi } from "@/lib/useApi";

type Rule = { id: string; code: string; name: string; description: string; field: string | null; params: string; severity: "ERROR" | "WARNING"; enabled: boolean; version: number };

export default function ValidationRulesPage() {
  const { data, error, reload } = useApi<Rule[]>("/api/v1/validation-rules");
  const [edits, setEdits] = useState<Record<string, Partial<Rule>>>({});
  const [msg, setMsg] = useState<{ kind: "success" | "error"; text: string } | null>(null);
  const canEdit = hasRole(loadSession(), "ADMIN", "MANAGER");

  const value = <K extends keyof Rule>(r: Rule, k: K): Rule[K] => (edits[r.id]?.[k] as Rule[K]) ?? r[k];
  const edit = (r: Rule, patch: Partial<Rule>) => setEdits({ ...edits, [r.id]: { ...edits[r.id], ...patch } });

  async function save(r: Rule) {
    setMsg(null);
    try {
      await api(`/api/v1/validation-rules/${r.id}`, { method: "PUT", body: { enabled: value(r, "enabled"), severity: value(r, "severity"), params: value(r, "params"), version: r.version } });
      const next = { ...edits };
      delete next[r.id];
      setEdits(next);
      setMsg({ kind: "success", text: `${r.code} saved. New transactions use it immediately.` });
      void reload();
    } catch (e) {
      setMsg({ kind: "error", text: describeError(e).message });
    }
  }

  return (
    <div className="space-y-4">
      <PageHeader title="Validation rules" subtitle="Global checks run on every invoice before workflow rules. ERROR blocks processing; WARNING is only recorded." />
      {msg && <Alert kind={msg.kind}>{msg.text}</Alert>}
      {error && <Alert kind="error">{error}</Alert>}
      <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500"><tr><th className="px-3 py-2">Rule</th><th className="px-3 py-2">Enabled</th><th className="px-3 py-2">Severity</th><th className="px-3 py-2">Parameters (JSON)</th><th className="px-3 py-2" /></tr></thead>
          <tbody>
            {data?.map((r) => (
              <tr key={r.id} className="border-t border-slate-100 align-top">
                <td className="px-3 py-2"><p className="font-medium">{r.name}</p><p className="text-xs text-slate-500">{r.description}</p><code className="text-[10px] text-slate-400">{r.code}</code></td>
                <td className="px-3 py-2"><input type="checkbox" disabled={!canEdit} checked={value(r, "enabled")} onChange={(e) => edit(r, { enabled: e.target.checked })} /></td>
                <td className="px-3 py-2">
                  <select disabled={!canEdit} value={value(r, "severity")} onChange={(e) => edit(r, { severity: e.target.value as Rule["severity"] })} className="rounded border border-slate-300 px-2 py-1 text-xs">
                    <option>ERROR</option><option>WARNING</option>
                  </select>
                </td>
                <td className="px-3 py-2"><input disabled={!canEdit} value={value(r, "params")} onChange={(e) => edit(r, { params: e.target.value })} className="w-64 rounded border border-slate-300 px-2 py-1 font-mono text-xs" /></td>
                <td className="px-3 py-2 text-right">{canEdit && edits[r.id] && <button onClick={() => void save(r)} className="rounded bg-indigo-600 px-2 py-1 text-xs text-white">Save</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
