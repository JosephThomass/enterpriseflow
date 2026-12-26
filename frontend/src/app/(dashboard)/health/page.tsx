"use client";

import { useEffect } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import StatusBadge from "@/components/StatusBadge";
import { fmtDateTime } from "@/lib/format";
import { useApi } from "@/lib/useApi";

type Health = {
  checkedAt: string;
  components: Record<string, { status: string; detail: string }>;
  transactionsByStatus: Record<string, number>;
  outboxPending: number;
  outboxOldestAgeSeconds: number | null;
  messagingProvider: string;
};

export default function HealthPage() {
  const { data, error, reload, loading } = useApi<Health>("/api/v1/system/health");

  useEffect(() => {
    const timer = setInterval(() => void reload(), 10_000);
    return () => clearInterval(timer);
  }, [reload]);

  return (
    <div className="space-y-5">
      <PageHeader title="System health" subtitle={`Refreshes every 10 seconds${data ? ` · last check ${fmtDateTime(data.checkedAt)}` : ""}`}
        actions={<button onClick={() => void reload()} className="rounded border border-slate-300 px-3 py-2 text-sm hover:bg-slate-50">{loading ? "Checking…" : "Check now"}</button>} />
      {error && <Alert kind="error">{error}</Alert>}
      {data && (
        <>
          <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">
            {Object.entries(data.components).map(([name, c]) => (
              <div key={name} className="rounded-lg border border-slate-200 bg-white p-4">
                <div className="flex items-center justify-between"><p className="font-medium capitalize">{name}</p><StatusBadge status={c.status} /></div>
                <p className="mt-1 text-xs text-slate-500">{c.detail}</p>
              </div>
            ))}
          </div>
          <div className="grid gap-5 lg:grid-cols-2">
            <section className="rounded-lg border border-slate-200 bg-white p-4">
              <h2 className="mb-2 font-medium">Messaging ({data.messagingProvider})</h2>
              <p className="text-sm">Outbox events waiting to be published: <strong>{data.outboxPending}</strong></p>
              <p className="text-sm">Oldest waiting: <strong>{data.outboxOldestAgeSeconds === null ? "none" : `${data.outboxOldestAgeSeconds}s`}</strong></p>
              {data.outboxOldestAgeSeconds !== null && data.outboxOldestAgeSeconds > 30 && (
                <div className="mt-2"><Alert kind="error">Events are not being published. Check that the broker is running.</Alert></div>
              )}
            </section>
            <section className="rounded-lg border border-slate-200 bg-white p-4">
              <h2 className="mb-2 font-medium">Transactions by status</h2>
              <ul className="space-y-1 text-sm">
                {Object.entries(data.transactionsByStatus).map(([s, n]) => (
                  <li key={s} className="flex items-center justify-between"><StatusBadge status={s} /><span>{n}</span></li>
                ))}
              </ul>
            </section>
          </div>
        </>
      )}
    </div>
  );
}
