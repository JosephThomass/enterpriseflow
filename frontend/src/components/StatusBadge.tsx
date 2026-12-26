const STYLES: Record<string, string> = {
  PENDING: "bg-slate-100 text-slate-700",
  PROCESSING: "bg-blue-100 text-blue-800",
  SUCCESSFUL: "bg-emerald-100 text-emerald-800",
  FAILED: "bg-red-100 text-red-800",
  RETRY_SCHEDULED: "bg-amber-100 text-amber-800",
  DEAD_LETTER: "bg-purple-100 text-purple-800",
  ACTIVE: "bg-emerald-100 text-emerald-800",
  SUSPENDED: "bg-amber-100 text-amber-800",
  REVOKED: "bg-slate-200 text-slate-600",
  UP: "bg-emerald-100 text-emerald-800",
  DOWN: "bg-red-100 text-red-800",
  UNKNOWN: "bg-slate-100 text-slate-600",
};

export default function StatusBadge({ status }: { status: string }) {
  return (
    <span className={`inline-block whitespace-nowrap rounded px-2 py-0.5 text-xs font-medium ${STYLES[status] ?? "bg-slate-100 text-slate-700"}`}>
      {status.replace("_", " ")}
    </span>
  );
}
