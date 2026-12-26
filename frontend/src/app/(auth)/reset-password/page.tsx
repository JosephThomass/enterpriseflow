"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import Alert from "@/components/Alert";
import FormField from "@/components/FormField";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";

function ResetForm() {
  const token = useSearchParams().get("token") ?? "";
  const [password, setPassword] = useState("");
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      await api("/api/v1/auth/password-reset/confirm", { method: "POST", body: { token, newPassword: password }, auth: false });
      setDone(true);
    } catch (err) {
      setError(describeError(err).message);
    }
  }

  if (!token) return <Alert kind="error">This reset link is missing its token.</Alert>;
  if (done) {
    return (
      <div className="space-y-4">
        <Alert kind="success">Password changed. Sign in with your new password.</Alert>
        <Link href="/login/" className="block text-center text-sm text-indigo-700 hover:underline">Go to sign in</Link>
      </div>
    );
  }
  return (
    <form onSubmit={submit} className="space-y-4">
      <h1 className="text-lg font-semibold">Choose a new password</h1>
      {error && <Alert kind="error">{error}</Alert>}
      <FormField label="New password" name="password" type="password" autoComplete="new-password" required
        value={password} onChange={(e) => setPassword(e.target.value)} />
      <button type="submit" className="w-full rounded bg-indigo-600 py-2 text-sm font-medium text-white hover:bg-indigo-700">
        Set password
      </button>
    </form>
  );
}

export default function ResetPasswordPage() {
  return (
    <Suspense fallback={<p className="text-sm text-slate-500">Loading…</p>}>
      <ResetForm />
    </Suspense>
  );
}
