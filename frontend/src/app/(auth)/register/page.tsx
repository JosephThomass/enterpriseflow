"use client";

import Link from "next/link";
import { useState } from "react";
import Alert from "@/components/Alert";
import FormField from "@/components/FormField";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";

export default function RegisterPage() {
  const [form, setForm] = useState({ fullName: "", email: "", password: "" });
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);

  const set = (key: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setForm({ ...form, [key]: e.target.value });

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      await api("/api/v1/auth/register", { method: "POST", body: form, auth: false });
      setDone(true);
    } catch (err) {
      const d = describeError(err);
      setError(d.message);
      setFieldErrors(d.fields);
    } finally {
      setBusy(false);
    }
  }

  if (done) {
    return (
      <div className="space-y-4">
        <Alert kind="success">Account created. You can sign in now.</Alert>
        <Link href="/login/" className="block text-center text-sm text-indigo-700 hover:underline">Go to sign in</Link>
      </div>
    );
  }

  return (
    <form onSubmit={submit} className="space-y-4">
      <h1 className="text-lg font-semibold">Create account</h1>
      {error && <Alert kind="error">{error}</Alert>}
      <FormField label="Full name" name="fullName" required value={form.fullName} onChange={set("fullName")}
        error={fieldErrors.fullName} />
      <FormField label="Email" name="email" type="email" required value={form.email} onChange={set("email")}
        error={fieldErrors.email} />
      <FormField label="Password" name="password" type="password" autoComplete="new-password" required
        value={form.password} onChange={set("password")} error={fieldErrors.password} />
      <p className="text-xs text-slate-500">At least 8 characters, with a letter and a digit.</p>
      <button type="submit" disabled={busy}
        className="w-full rounded bg-indigo-600 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-60">
        {busy ? "Creating…" : "Create account"}
      </button>
      <p className="text-center text-sm">
        <Link href="/login/" className="text-indigo-700 hover:underline">Already have an account? Sign in</Link>
      </p>
    </form>
  );
}
