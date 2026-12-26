"use client";

import { useCallback, useEffect, useState } from "react";
import Alert from "@/components/Alert";
import { api, type Page } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { hasRole, loadSession } from "@/lib/session";

type User = {
  id: string;
  email: string;
  fullName: string;
  enabled: boolean;
  roles: string[];
  lockedUntil: string | null;
  createdAt: string;
};

const ALL_ROLES = ["ADMIN", "MANAGER", "DEVELOPER"];

export default function UsersPage() {
  const session = loadSession();
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page<User> | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      const q = encodeURIComponent(query);
      setData(await api<Page<User>>(`/api/v1/users?q=${q}&page=${page}&size=20`));
    } catch (e) {
      setError(describeError(e).message);
    }
  }, [query, page]);

  useEffect(() => {
    void load();
  }, [load]);

  async function toggleRole(user: User, role: string) {
    const roles = user.roles.includes(role) ? user.roles.filter((r) => r !== role) : [...user.roles, role];
    await update(`/api/v1/users/${user.id}/roles`, { roles }, `Roles updated for ${user.email}`);
  }

  async function toggleEnabled(user: User) {
    await update(`/api/v1/users/${user.id}/status`, { enabled: !user.enabled },
      `${user.email} ${user.enabled ? "disabled" : "enabled"}`);
  }

  async function update(path: string, body: unknown, message: string) {
    setError(null);
    setNotice(null);
    try {
      await api(path, { method: "PUT", body });
      setNotice(message);
      await load();
    } catch (e) {
      setError(describeError(e).message);
    }
  }

  if (!hasRole(session, "ADMIN")) {
    return <Alert kind="error">Only administrators can manage users.</Alert>;
  }

  return (
    <div className="space-y-4">
      <header className="flex items-end justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Users & roles</h1>
          <p className="text-sm text-slate-500">Grant roles and enable or disable accounts. Changes are audited.</p>
        </div>
        <input
          placeholder="Search name or email"
          value={query}
          onChange={(e) => {
            setPage(0);
            setQuery(e.target.value);
          }}
          className="w-64 rounded border border-slate-300 px-3 py-2 text-sm"
        />
      </header>

      {error && <Alert kind="error">{error}</Alert>}
      {notice && <Alert kind="success">{notice}</Alert>}

      <div className="overflow-hidden rounded-lg border border-slate-200 bg-white">
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-2">User</th>
              <th className="px-4 py-2">Roles</th>
              <th className="px-4 py-2">Status</th>
              <th className="px-4 py-2">Created</th>
              <th className="px-4 py-2" />
            </tr>
          </thead>
          <tbody>
            {data?.content.map((u) => {
              const locked = u.lockedUntil && new Date(u.lockedUntil) > new Date();
              return (
                <tr key={u.id} className="border-t border-slate-100">
                  <td className="px-4 py-2">
                    <p className="font-medium">{u.fullName}</p>
                    <p className="text-xs text-slate-500">{u.email}</p>
                  </td>
                  <td className="px-4 py-2">
                    <div className="flex gap-3">
                      {ALL_ROLES.map((role) => (
                        <label key={role} className="flex items-center gap-1 text-xs">
                          <input type="checkbox" checked={u.roles.includes(role)} onChange={() => void toggleRole(u, role)} />
                          {role}
                        </label>
                      ))}
                    </div>
                  </td>
                  <td className="px-4 py-2">
                    {!u.enabled ? (
                      <span className="rounded bg-slate-200 px-2 py-0.5 text-xs">Disabled</span>
                    ) : locked ? (
                      <span className="rounded bg-amber-100 px-2 py-0.5 text-xs text-amber-800">Locked</span>
                    ) : (
                      <span className="rounded bg-emerald-100 px-2 py-0.5 text-xs text-emerald-800">Active</span>
                    )}
                  </td>
                  <td className="px-4 py-2 text-xs text-slate-500">{new Date(u.createdAt).toLocaleDateString()}</td>
                  <td className="px-4 py-2 text-right">
                    <button onClick={() => void toggleEnabled(u)}
                      className="rounded border border-slate-300 px-2 py-1 text-xs hover:bg-slate-50">
                      {u.enabled ? "Disable" : "Enable"}
                    </button>
                  </td>
                </tr>
              );
            })}
            {data && data.content.length === 0 && (
              <tr>
                <td colSpan={5} className="px-4 py-6 text-center text-slate-500">No users match.</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {data && data.totalPages > 1 && (
        <div className="flex items-center justify-end gap-2 text-sm">
          <button disabled={page === 0} onClick={() => setPage(page - 1)}
            className="rounded border px-2 py-1 disabled:opacity-40">Previous</button>
          <span>Page {page + 1} of {data.totalPages}</span>
          <button disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}
            className="rounded border px-2 py-1 disabled:opacity-40">Next</button>
        </div>
      )}
    </div>
  );
}
