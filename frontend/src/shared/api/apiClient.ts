/**
 * apiFetch : façade unique d'appel à l'API (patterns Facade et Proxy, docs/design/frontend.md).
 * Elle pose le jeton, X-Correlation-Id et Idempotency-Key, traduit ProblemDetail en ApiError,
 * et, sur 401, ne lance qu'un seul rafraîchissement à la fois puis rejoue la requête.
 */
import { messageForCode } from './errors';
import { tokenStore } from './tokenStore';

export class ApiError extends Error {
  readonly code: string;
  readonly status: number;
  readonly correlationId: string | undefined;

  constructor(code: string, status: number, correlationId?: string) {
    super(messageForCode(code));
    this.name = 'ApiError';
    this.code = code;
    this.status = status;
    this.correlationId = correlationId;
  }
}

/**
 * Adresse invalide, accès refusé ou ressource absente (contracts/errors/) : recommencer n'y changerait rien.
 * Toute autre erreur est une panne, à ne jamais présenter comme « introuvable ».
 */
export function isMissing(error: unknown): boolean {
  return error instanceof ApiError && [400, 403, 404].includes(error.status);
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  idempotencyKey?: string;
  query?: Record<string, string | number | boolean | undefined>;
}

function buildUrl(path: string, query?: RequestOptions['query']): string {
  if (!query) return path;
  const usp = new URLSearchParams();
  for (const [k, v] of Object.entries(query)) {
    if (v !== undefined && v !== '') usp.set(k, String(v));
  }
  const qs = usp.toString();
  return qs ? `${path}?${qs}` : path;
}

function headersFor(options: RequestOptions, correlationId: string): Record<string, string> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    'X-Correlation-Id': correlationId,
  };
  const token = tokenStore.get();
  if (token) headers['Authorization'] = `Bearer ${token}`;
  if (options.idempotencyKey) headers['Idempotency-Key'] = options.idempotencyKey;
  return headers;
}

let notifyExpired: () => void = () => undefined;

/** Prévient l'application quand le serveur refuse de prolonger une session ouverte. */
export function onSessionExpired(listener: () => void): () => void {
  notifyExpired = listener;
  return () => {
    notifyExpired = () => undefined;
  };
}

let refreshing: Promise<boolean> | null = null;

/** Un seul rafraîchissement à la fois ; sert aussi à rouvrir la session au chargement de la page. */
export async function refreshSession(): Promise<boolean> {
  if (!refreshing) {
    refreshing = (async () => {
      try {
        const res = await fetch('/api/auth/refresh', { method: 'POST', credentials: 'include' });
        // Seul un 401 ferme la session : une panne passagère ne déconnecte personne.
        if (res.status === 401 && tokenStore.get()) {
          tokenStore.clear();
          notifyExpired();
        }
        if (!res.ok) return false;
        const data = (await res.json()) as { accessToken?: string };
        if (data.accessToken) {
          tokenStore.set(data.accessToken);
          return true;
        }
        return false;
      } catch {
        return false;
      } finally {
        refreshing = null;
      }
    })();
  }
  return refreshing;
}

interface RawResponse {
  status: number;
  body: unknown;
}

async function send(path: string, options: RequestOptions, correlationId: string): Promise<RawResponse> {
  const res = await fetch(`/api${path}`, {
    method: options.method ?? 'GET',
    headers: headersFor(options, correlationId),
    credentials: 'include',
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
  });
  const text = await res.text();
  return { status: res.status, body: text ? JSON.parse(text) : null };
}

export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const correlationId = crypto.randomUUID();
  const url = buildUrl(path, options.query);

  let raw = await send(url, options, correlationId);

  if (raw.status === 401) {
    const refreshed = await refreshSession();
    if (refreshed) raw = await send(url, options, correlationId);
  }

  if (raw.status >= 400) {
    const problem = (raw.body ?? {}) as { code?: string; correlationId?: string };
    throw new ApiError(problem.code ?? 'COMMON_INTERNAL_ERROR', raw.status, problem.correlationId ?? correlationId);
  }

  return raw.body as T;
}
