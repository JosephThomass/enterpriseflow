import { ApiError } from "./api";

/** Splits an API error into a top message and per-field messages for forms. */
export function describeError(e: unknown): { message: string; fields: Record<string, string> } {
  if (e instanceof ApiError) {
    const fields: Record<string, string> = {};
    e.errors.forEach((v) => (fields[v.field] = v.message));
    return { message: e.message, fields };
  }
  return { message: "Cannot reach the server. Is the API running?", fields: {} };
}
