export const fmtDateTime = (iso?: string | null) => (iso ? new Date(iso).toLocaleString() : "—");
export const fmtDate = (iso?: string | null) => (iso ? new Date(iso).toLocaleDateString() : "—");
export const fmtMoney = (n?: number | null, currency?: string | null) =>
  n === null || n === undefined ? "—" : `${currency ?? ""} ${Number(n).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`.trim();
export const fmtMs = (ms?: number | null) =>
  ms === null || ms === undefined ? "—" : ms < 1000 ? `${Math.round(ms)} ms` : `${(ms / 1000).toFixed(2)} s`;

/** yyyy-mm-dd for <input type="date">, n days before today. */
export const isoDay = (daysAgo = 0) => {
  const d = new Date();
  d.setDate(d.getDate() - daysAgo);
  return d.toISOString().slice(0, 10);
};

export const query = (params: Record<string, string | number | undefined | null | string[]>) => {
  const q = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (Array.isArray(v)) v.forEach((x) => x && q.append(k, x));
    else if (v !== undefined && v !== null && v !== "") q.set(k, String(v));
  });
  const s = q.toString();
  return s ? `?${s}` : "";
};
