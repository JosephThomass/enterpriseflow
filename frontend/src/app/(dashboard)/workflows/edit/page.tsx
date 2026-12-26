"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { fmtDateTime } from "@/lib/format";
import { hasRole, loadSession } from "@/lib/session";
import type { RuleDefinition, Workflow } from "@/lib/types";
import { useApi } from "@/lib/useApi";

type RuleType = { type: string; description: string; params: Record<string, string> };
type Version = { id: string; versionNumber: number; definition: Workflow["definition"]; changeNote: string | null; createdAt: string };
type ValidationRule = { code: string; name: string };

const DEFAULT_PARAMS: Record<string, Record<string, unknown>> = {
  AMOUNT_THRESHOLD: { maxAmount: 500000 },
  SUPPLIER_VERIFICATION: { requireGstinFormat: true, blockedTaxIds: [] },
  DUPLICATE_DETECTION: { windowDays: 30 },
  CURRENCY_VALIDATION: { allowedCurrencies: ["INR", "USD"] },
  MANDATORY_FIELDS: { fields: ["supplier.email"] },
};

function Editor() {
  const id = useSearchParams().get("id");
  const router = useRouter();
  const canEdit = hasRole(loadSession(), "ADMIN", "MANAGER");
  const ruleTypes = useApi<RuleType[]>("/api/v1/workflows/rule-types");
  const validationRules = useApi<ValidationRule[]>("/api/v1/validation-rules");
  const existing = useApi<Workflow>(id ? `/api/v1/workflows/${id}` : null);
  const versions = useApi<Version[]>(id ? `/api/v1/workflows/${id}/versions` : null);

  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [rules, setRules] = useState<{ type: string; params: string }[]>([]);
  const [disabled, setDisabled] = useState<string[]>([]);
  const [changeNote, setChangeNote] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState<string | null>(null);

  useEffect(() => {
    const wf = existing.data;
    if (wf) {
      setName(wf.name);
      setDescription(wf.description ?? "");
      setRules(wf.definition.rules.map((r) => ({ type: r.type, params: JSON.stringify(r.params, null, 0) })));
      setDisabled(wf.definition.disabledValidationRules);
    }
  }, [existing.data]);

  const unused = (ruleTypes.data ?? []).filter((t) => !rules.some((r) => r.type === t.type));
  const move = (i: number, d: number) => {
    const next = [...rules];
    const [item] = next.splice(i, 1);
    next.splice(i + d, 0, item);
    setRules(next);
  };

  async function save(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setSaved(null);
    let parsed: RuleDefinition[];
    try {
      parsed = rules.map((r) => ({ type: r.type, params: r.params.trim() ? JSON.parse(r.params) : {} }));
    } catch {
      setError("One of the rule parameter boxes is not valid JSON.");
      return;
    }
    const body = { name, description, rules: parsed, disabledValidationRules: disabled, changeNote: changeNote || null, version: existing.data?.version };
    try {
      const wf = await api<Workflow>(id ? `/api/v1/workflows/${id}` : "/api/v1/workflows", { method: id ? "PUT" : "POST", body });
      setSaved(`Saved as version ${wf.currentVersion}.`);
      setChangeNote("");
      if (!id) router.replace(`/workflows/edit/?id=${wf.id}`);
      else { void existing.reload(); void versions.reload(); }
    } catch (err) {
      setError(describeError(err).message);
    }
  }

  const box = "w-full rounded border border-slate-300 px-3 py-2 text-sm";
  return (
    <div className="max-w-5xl space-y-5">
      <PageHeader title={id ? `Workflow: ${existing.data?.name ?? ""}` : "New workflow"}
        subtitle="Rules run top to bottom. Validation rules run first; the checked ones are skipped for this workflow." />
      {error && <Alert kind="error">{error}</Alert>}
      {saved && <Alert kind="success">{saved}</Alert>}
      <form onSubmit={save} className="space-y-4">
        <fieldset disabled={!canEdit} className="space-y-4">
          <section className="grid gap-3 rounded-lg border border-slate-200 bg-white p-4 md:grid-cols-2">
            <label className="text-sm"><span className="text-slate-600">Name</span><input required value={name} onChange={(e) => setName(e.target.value)} className={box} /></label>
            <label className="text-sm"><span className="text-slate-600">Description</span><input value={description} onChange={(e) => setDescription(e.target.value)} className={box} /></label>
          </section>
          <section className="rounded-lg border border-slate-200 bg-white p-4">
            <h2 className="mb-2 font-medium">Business rules (processing sequence)</h2>
            <div className="space-y-2">
              {rules.map((r, i) => (
                <div key={r.type} className="flex items-start gap-2 rounded border border-slate-200 p-2">
                  <span className="mt-2 w-6 text-center text-sm text-slate-500">{i + 1}</span>
                  <div className="flex-1">
                    <p className="text-sm font-medium">{r.type}</p>
                    <p className="text-xs text-slate-500">{ruleTypes.data?.find((t) => t.type === r.type)?.description}</p>
                    <input value={r.params} onChange={(e) => setRules(rules.map((x, j) => (j === i ? { ...x, params: e.target.value } : x)))}
                      className="mt-1 w-full rounded border border-slate-300 px-2 py-1 font-mono text-xs" />
                  </div>
                  <div className="flex flex-col gap-1 text-xs">
                    <button type="button" disabled={i === 0} onClick={() => move(i, -1)} className="rounded border px-2 disabled:opacity-30">↑</button>
                    <button type="button" disabled={i === rules.length - 1} onClick={() => move(i, 1)} className="rounded border px-2 disabled:opacity-30">↓</button>
                    <button type="button" onClick={() => setRules(rules.filter((_, j) => j !== i))} className="rounded border px-2 text-red-600">✕</button>
                  </div>
                </div>
              ))}
            </div>
            {unused.length > 0 && (
              <div className="mt-3 flex flex-wrap gap-2">
                {unused.map((t) => (
                  <button key={t.type} type="button" onClick={() => setRules([...rules, { type: t.type, params: JSON.stringify(DEFAULT_PARAMS[t.type] ?? {}) }])}
                    className="rounded border border-dashed border-slate-400 px-2 py-1 text-xs hover:bg-slate-50">+ {t.type}</button>
                ))}
              </div>
            )}
          </section>
          <section className="rounded-lg border border-slate-200 bg-white p-4">
            <h2 className="mb-2 font-medium">Skip these validation rules</h2>
            <div className="grid gap-1 text-sm md:grid-cols-2">
              {validationRules.data?.map((v) => (
                <label key={v.code} className="flex items-center gap-2">
                  <input type="checkbox" checked={disabled.includes(v.code)}
                    onChange={() => setDisabled(disabled.includes(v.code) ? disabled.filter((c) => c !== v.code) : [...disabled, v.code])} />
                  {v.name} <code className="text-[10px] text-slate-400">{v.code}</code>
                </label>
              ))}
            </div>
          </section>
          <section className="flex items-end gap-3">
            <label className="flex-1 text-sm"><span className="text-slate-600">Change note</span><input value={changeNote} onChange={(e) => setChangeNote(e.target.value)} placeholder="What changed and why" className={box} /></label>
            <button type="submit" className="rounded bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-700 disabled:opacity-50">{id ? "Save new version" : "Create workflow"}</button>
          </section>
        </fieldset>
      </form>
      {id && (
        <section className="rounded-lg border border-slate-200 bg-white p-4">
          <h2 className="mb-2 font-medium">Version history</h2>
          <ul className="divide-y divide-slate-100 text-sm">
            {versions.data?.map((v) => (
              <li key={v.id} className="py-2">
                <p><span className="font-medium">v{v.versionNumber}</span> · {fmtDateTime(v.createdAt)} {v.changeNote && <span className="text-slate-600">— {v.changeNote}</span>}</p>
                <p className="text-xs text-slate-500">{v.definition.rules.map((r) => r.type).join(" → ")}</p>
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}

export default function WorkflowEditPage() {
  return <Suspense fallback={null}><Editor /></Suspense>;
}
