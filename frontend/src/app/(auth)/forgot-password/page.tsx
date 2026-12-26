"use client";

import Link from "next/link";
import { useState } from "react";
import Alert from "@/components/Alert";
import FormField from "@/components/FormField";
import { api } from "@/lib/api";
import { describeError } from "@/lib/errors";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      await api("/api/v1/auth/password-reset/request", { method: "POST", body: { email }, auth: false });
      setSent(true);
    } catch (err) {
      setError(describeError(err).message);
    }
  }

  return (
    <form onSubmit={submit} className="space-y-4">
      <h1 className="text-lg font-semibold">Reset password</h1>
      {sent ? (
        <Alert kind="info">
          If an account exists for that email, a reset link has been issued. In this demo the link is written to the
          API log: run <code>docker compose logs api</code>.
        </Alert>
      ) : (
        <>
          {error && <Alert kind="error">{error}</Alert>}
          <FormField label="Email" name="email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
          <button type="submit" className="w-full rounded bg-indigo-600 py-2 text-sm font-medium text-white hover:bg-indigo-700">
            Send reset link
          </button>
        </>
      )}
      <p className="text-center text-sm">
        <Link href="/login/" className="text-indigo-700 hover:underline">Back to sign in</Link>
      </p>
    </form>
  );
}
