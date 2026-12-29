import { APP_CONFIG } from '../config/env';

export class ApiError extends Error {
  status: number;
  service?: string;
  details?: unknown;

  constructor(message: string, status: number, service?: string, details?: unknown) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.service = service;
    this.details = details;
  }
}

type TokenProvider = () => Promise<string | null>;
type UnauthorizedHandler = () => void;

let tokenProvider: TokenProvider = async () => null;
let onUnauthorized: UnauthorizedHandler = () => {};

export function configureHttpClient(provider: TokenProvider, unauthorizedCallback: UnauthorizedHandler) {
  tokenProvider = provider;
  onUnauthorized = unauthorizedCallback;
}

export interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
  skipAuth?: boolean;
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { body, skipAuth = false, headers: customHeaders, ...rest } = options;
  const headers = new Headers(customHeaders);

  if (body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  if (!skipAuth) {
    const token = await tokenProvider();
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }
  }

  const url = path.startsWith('http')
    ? path
    : `${APP_CONFIG.gatewayUrl.replace(/\/$/, '')}${path.startsWith('/') ? path : `/${path}`}`;

  let response: Response;
  try {
    response = await fetch(url, {
      ...rest,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(
      'Unable to reach the AutoHub API Gateway. Please verify the backend stack is running.',
      0,
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  let parsed: unknown = null;
  if (text) {
    try {
      parsed = JSON.parse(text);
    } catch {
      parsed = text;
    }
  }

  if (!response.ok) {
    if (response.status === 401 && !skipAuth) {
      onUnauthorized();
    }

    const obj = typeof parsed === 'object' && parsed !== null ? (parsed as Record<string, unknown>) : null;
    const message =
      (obj?.message as string | undefined) ||
      (obj?.error_description as string | undefined) ||
      (obj?.error as string | undefined) ||
      (typeof parsed === 'string' && parsed.trim() ? parsed : null) ||
      (response.status === 403
        ? 'You do not have permission for this action with your current role.'
        : response.status === 503
          ? 'This microservice is temporarily unavailable (Circuit Breaker fallback).'
          : `Request failed with HTTP ${response.status}`);

    throw new ApiError(message, response.status, obj?.service as string | undefined, parsed);
  }

  return parsed as T;
}
