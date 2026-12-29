import { APP_CONFIG, OIDC_URLS } from '../config/env';
import type { AuthSession, AuthUser, JwtPayload, LoginCredentials, RoleName, TokenResponse } from '../types/auth';

const SESSION_STORAGE_KEY = 'autohub_session_v1';
const PKCE_VERIFIER_KEY = 'autohub_pkce_verifier';
const PKCE_STATE_KEY = 'autohub_pkce_state';

const KNOWN_ROLES = new Set<RoleName>([
  'ADMIN',
  'GARAGE',
  'MECHANIC',
  'BUYER',
  'SELLER',
  'CUSTOMER',
  'USER',
  'SHOP',
]);

export function decodeJwt(token: string): JwtPayload {
  const parts = token.split('.');
  if (parts.length < 2) {
    throw new Error('Invalid JWT format');
  }
  const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
  const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
  const decoded = atob(padded);
  const bytes = Uint8Array.from(decoded, (c) => c.charCodeAt(0));
  const json = new TextDecoder().decode(bytes);
  return JSON.parse(json) as JwtPayload;
}

export function extractUserFromToken(token: string): AuthUser {
  const payload = decodeJwt(token);
  const rawRoles = payload.realm_access?.roles ?? [];
  const roles = rawRoles
    .map((r) => r.toUpperCase() as RoleName)
    .filter((r) => KNOWN_ROLES.has(r));

  const username = payload.preferred_username || payload.email || 'user';
  const firstName = payload.given_name || username;
  const lastName = payload.family_name || '';
  const fullName = payload.name || `${firstName} ${lastName}`.trim() || username;

  return {
    id: payload.sub,
    username,
    email: payload.email || `${username}@autohub.tn`,
    firstName,
    lastName,
    fullName,
    roles,
  };
}

export function buildSession(tokenResponse: TokenResponse): AuthSession {
  const user = extractUserFromToken(tokenResponse.access_token);
  const expiresAt = Date.now() + Math.max(tokenResponse.expires_in - 15, 10) * 1000;
  return {
    accessToken: tokenResponse.access_token,
    refreshToken: tokenResponse.refresh_token,
    expiresAt,
    user,
  };
}

export function loadStoredSession(): AuthSession | null {
  try {
    const raw = localStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as AuthSession;
    if (!parsed?.accessToken || !parsed?.user?.id) return null;
    return parsed;
  } catch {
    return null;
  }
}

export function saveStoredSession(session: AuthSession | null) {
  if (!session) {
    localStorage.removeItem(SESSION_STORAGE_KEY);
  } else {
    localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
  }
}

export async function loginWithPassword(credentials: LoginCredentials): Promise<AuthSession> {
  const body = new URLSearchParams({
    grant_type: 'password',
    client_id: APP_CONFIG.keycloakClientId,
    username: credentials.username.trim(),
    password: credentials.password,
  });

  const res = await fetch(OIDC_URLS.token, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
  });

  const data = (await res.json().catch(() => ({}))) as Partial<TokenResponse> & {
    error_description?: string;
    error?: string;
  };

  if (!res.ok || !data.access_token) {
    throw new Error(data.error_description || data.error || 'Invalid username or password.');
  }

  return buildSession(data as TokenResponse);
}

export async function refreshAccessToken(refreshToken: string): Promise<AuthSession> {
  const body = new URLSearchParams({
    grant_type: 'refresh_token',
    client_id: APP_CONFIG.keycloakClientId,
    refresh_token: refreshToken,
  });

  const res = await fetch(OIDC_URLS.token, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
  });

  const data = (await res.json().catch(() => ({}))) as Partial<TokenResponse>;
  if (!res.ok || !data.access_token) {
    throw new Error('Session expired. Please sign in again.');
  }

  return buildSession(data as TokenResponse);
}

export async function revokeKeycloakSession(refreshToken?: string): Promise<void> {
  if (!refreshToken) return;
  try {
    const body = new URLSearchParams({
      client_id: APP_CONFIG.keycloakClientId,
      refresh_token: refreshToken,
    });
    await fetch(OIDC_URLS.logout, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body,
    });
  } catch {
    // Best-effort revocation; local session is always cleared
  }
}

// ===== OIDC Authorization Code + PKCE (for Keycloak Self-Registration / Hosted Login) =====
function randomBase64Url(length = 48): string {
  const array = new Uint8Array(length);
  crypto.getRandomValues(array);
  return btoa(String.fromCharCode(...array))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
}

async function sha256Base64Url(value: string): Promise<string> {
  const data = new TextEncoder().encode(value);
  const digest = await crypto.subtle.digest('SHA-256', data);
  return btoa(String.fromCharCode(...new Uint8Array(digest)))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
}

export async function buildKeycloakRegistrationUrl(redirectPath = '/garages'): Promise<string> {
  const verifier = randomBase64Url(48);
  const challenge = await sha256Base64Url(verifier);
  const state = randomBase64Url(24);
  sessionStorage.setItem(PKCE_VERIFIER_KEY, verifier);
  sessionStorage.setItem(PKCE_STATE_KEY, JSON.stringify({ state, redirectPath }));

  const redirectUri = `${window.location.origin}/auth/callback`;
  const params = new URLSearchParams({
    client_id: APP_CONFIG.keycloakClientId,
    redirect_uri: redirectUri,
    response_type: 'code',
    scope: 'openid profile email',
    code_challenge: challenge,
    code_challenge_method: 'S256',
    state,
  });

  return `${OIDC_URLS.registrations}?${params.toString()}`;
}

export async function exchangeAuthorizationCode(
  code: string,
  returnedState: string | null,
): Promise<{ session: AuthSession; redirectPath: string }> {
  const verifier = sessionStorage.getItem(PKCE_VERIFIER_KEY);
  const rawState = sessionStorage.getItem(PKCE_STATE_KEY);
  sessionStorage.removeItem(PKCE_VERIFIER_KEY);
  sessionStorage.removeItem(PKCE_STATE_KEY);

  let redirectPath = '/garages';
  if (rawState) {
    try {
      const parsed = JSON.parse(rawState) as { state: string; redirectPath: string };
      if (returnedState && parsed.state !== returnedState) {
        throw new Error('OAuth state mismatch. Please try again.');
      }
      redirectPath = parsed.redirectPath || '/garages';
    } catch (e) {
      if (e instanceof Error && e.message.includes('state mismatch')) throw e;
    }
  }

  if (!verifier) {
    throw new Error('Missing PKCE verification state. Please restart sign-up.');
  }

  const body = new URLSearchParams({
    grant_type: 'authorization_code',
    client_id: APP_CONFIG.keycloakClientId,
    code,
    redirect_uri: `${window.location.origin}/auth/callback`,
    code_verifier: verifier,
  });

  const res = await fetch(OIDC_URLS.token, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
  });

  const data = (await res.json().catch(() => ({}))) as Partial<TokenResponse> & {
    error_description?: string;
  };
  if (!res.ok || !data.access_token) {
    throw new Error(data.error_description || 'Could not complete Keycloak registration callback.');
  }

  return { session: buildSession(data as TokenResponse), redirectPath };
}
