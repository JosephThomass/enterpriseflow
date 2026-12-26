"use client";

import { useState } from "react";
import Alert from "@/components/Alert";
import FormField from "@/components/FormField";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";
import { loadSession, saveSession, type SessionUser } from "@/lib/session";

export default function ProfilePage() {
  const session = loadSession();
  const [fullName, setFullName] = useState(session?.user.fullName ?? "");
  const [pw, setPw] = useState({ currentPassword: "", newPassword: "" });
  const [msg, setMsg] = useState<{ kind: "success" | "error"; text: string } | null>(null);

  async function saveName(e: React.FormEvent) {
    e.preventDefault();
    try {
      const user = await api<SessionUser>("/api/v1/users/me", { method: "PUT", body: { fullName } });
      if (session) saveSession({ ...session, user });
      setMsg({ kind: "success", text: "Profile updated." });
    } catch (err) {
      setMsg({ kind: "error", text: describeError(err).message });
    }
  }

  async function changePassword(e: React.FormEvent) {
    e.preventDefault();
    try {
      await api("/api/v1/users/me/password", { method: "PUT", body: pw });
      setPw({ currentPassword: "", newPassword: "" });
      setMsg({ kind: "success", text: "Password changed. Other sessions were signed out." });
    } catch (err) {
      setMsg({ kind: "error", text: describeError(err).message });
    }
  }

  return (
    <div className="max-w-md space-y-6">
      <h1 className="text-2xl font-semibold">Profile</h1>
      {msg && <Alert kind={msg.kind}>{msg.text}</Alert>}
      <form onSubmit={saveName} className="space-y-3 rounded-lg border border-slate-200 bg-white p-5">
        <p className="text-sm text-slate-500">{session?.user.email}</p>
        <FormField label="Full name" name="fullName" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
        <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm text-white hover:bg-indigo-700">Save</button>
      </form>
      <form onSubmit={changePassword} className="space-y-3 rounded-lg border border-slate-200 bg-white p-5">
        <h2 className="font-medium">Change password</h2>
        <FormField label="Current password" name="currentPassword" type="password" required value={pw.currentPassword}
          onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} />
        <FormField label="New password" name="newPassword" type="password" required value={pw.newPassword}
          onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} />
        <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm text-white hover:bg-indigo-700">Change password</button>
      </form>
    </div>
  );
}
