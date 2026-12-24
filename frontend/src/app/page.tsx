"use client";

import { useCallback, useEffect, useState } from "react";
import { API_URL, apiGet, type SystemInfo } from "@/lib/api";

type State =
  | { kind: "loading" }
  | { kind: "up"; info: SystemInfo }
  | { kind: "down"; error: string };

export default function DashboardPage() {
  const [state, setState] = useState<State>({ kind: "loading" });

  const check = useCallback(async () => {
    setState({ kind: "loading" });
    try {
      const info = await apiGet<SystemInfo>("/api/v1/system/info");
      setState({ kind: "up", info });
    } catch (e) {
      setState({ kind: "down", error: e instanceof Error ? e.message : String(e) });
    }
  }, []);

  useEffect(() => {
    void check();
  }, [check]);

  return (
    <div className="max-w-3xl space-y-6">
      <header>
        <h1 className="text-2xl font-semibold">Dashboard</h1>
        <p className="text-sm text-slate-500">
          Analytics appear here once invoice processing is built. For now this page checks that the backend is reachable.
        </p>
      </header>

      <section className="rounded-lg border border-slate-200 bg-white p-5">
        <div className="flex items-center justify-between">
          <h2 className="font-medium">API connection</h2>
          <button
            onClick={() => void check()}
            className="rounded bg-indigo-600 px-3 py-1.5 text-sm text-white hover:bg-indigo-700"
          >
            Check again
          </button>
        </div>
        <p className="mt-1 text-xs text-slate-500">{API_URL}/api/v1/system/info</p>

        <div className="mt-4 text-sm">
          {state.kind === "loading" && <p className="text-slate-500">Checking…</p>}
          {state.kind === "up" && (
            <div className="flex items-center gap-2">
              <span className="h-2.5 w-2.5 rounded-full bg-emerald-500" />
              <span>
                <strong>{state.info.service}</strong> is {state.info.status} — server time{" "}
                {new Date(state.info.serverTime).toLocaleString()}
              </span>
            </div>
          )}
          {state.kind === "down" && (
            <div className="flex items-center gap-2 text-red-700">
              <span className="h-2.5 w-2.5 rounded-full bg-red-500" />
              <span>Cannot reach the API ({state.error}). Is the api container running?</span>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
