import { clearSession, loadSession, saveSession, type Session } from "./session";

export const API_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

export type FieldViolation = { field: string; code: string; message: string };

/** Error carrying the API's RFC 7807 problem details. */
export class ApiError extends Error {
  constructor(
    public status: number,
    public code: string,
    message: string,
    public errors: FieldViolation[] = [],
    public correlationId?: string,
  ) {
    super(message);
  }
}

async function toApiError(res: Response): Promise<ApiError> {
  try {
    const body = await res.json();
    return new ApiError(res.status, body.code ?? `HTTP_${res.status}`, body.detail ?? res.statusText,
      body.errors ?? [], body.correlationId);
  } catch {
    return new ApiError(res.status, `HTTP_${res.status}`, res.statusText);
  }
}

let refreshing: Promise<boolean> | null = null;

/** Exchanges the refresh token for a new pair. Concurrent callers share one request. */
async function refreshSession(): Promise<boolean> {
  const session = loadSession();
  if (!session) return false;
  refreshing ??= (async () => {
    try {
      const res = await fetch(`${API_URL}/api/v1/auth/refresh`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ refreshToken: session.refreshToken }),
      });
      if (!res.ok) return false;
      const data = await res.json();
      saveSession({ accessToken: data.accessToken, refreshToken: data.refreshToken, user: data.user });
      return true;
    } catch {
      return false;
    } finally {
      setTimeout(() => (refreshing = null), 0);
    }
  })();
  return refreshing;
}

type Options = { method?: string; body?: unknown; auth?: boolean };

export async function api<T>(path: string, options: Options = {}): Promise<T> {
  const { method = "GET", body, auth = true } = options;
  const send = () => {
    const headers: Record<string, string> = { Accept: "application/json" };
    if (body !== undefined) headers["Content-Type"] = "application/json";
    const session = loadSession();
    if (auth && session) headers.Authorization = `Bearer ${session.accessToken}`;
    return fetch(`${API_URL}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  };

  let res = await send();
  if (res.status === 401 && auth && (await refreshSession())) {
    res = await send();
  }
  if (res.status === 401 && auth) {
    clearSession();
    if (typeof window !== "undefined" && !window.location.pathname.startsWith("/login")) {
      window.location.href = "/login/";
    }
  }
  if (!res.ok) throw await toApiError(res);
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}

export async function login(email: string, password: string): Promise<Session> {
  const data = await api<Session & { user: Session["user"] }>("/api/v1/auth/login", {
    method: "POST",
    body: { email, password },
    auth: false,
  });
  const session = { accessToken: data.accessToken, refreshToken: data.refreshToken, user: data.user };
  saveSession(session);
  return session;
}

export async function logout(): Promise<void> {
  const session = loadSession();
  clearSession();
  if (session) {
    try {
      await api("/api/v1/auth/logout", { method: "POST", body: { refreshToken: session.refreshToken }, auth: false });
    } catch {
      /* already logged out locally */
    }
  }
}

export type Page<T> = { content: T[]; page: number; size: number; totalElements: number; totalPages: number };
export type SystemInfo = { service: string; status: string; serverTime: string };

/** Kept for the dashboard's connectivity check. */
export function apiGet<T>(path: string): Promise<T> {
  return api<T>(path, { auth: false });
}
