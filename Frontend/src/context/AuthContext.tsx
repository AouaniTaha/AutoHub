import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import {
  buildKeycloakRegistrationUrl,
  exchangeAuthorizationCode,
  loadStoredSession,
  loginWithPassword,
  refreshAccessToken,
  revokeKeycloakSession,
  saveStoredSession,
} from '../api/authApi';
import { configureHttpClient } from '../api/httpClient';
import type { AuthSession, AuthUser, LoginCredentials, RoleName } from '../types/auth';

interface AuthContextValue {
  session: AuthSession | null;
  user: AuthUser | null;
  isAuthenticated: boolean;
  isInitializing: boolean;
  login: (credentials: LoginCredentials) => Promise<AuthSession>;
  logout: () => Promise<void>;
  startKeycloakRegistration: (redirectPath?: string) => Promise<void>;
  completeOAuthCallback: (code: string, state: string | null) => Promise<string>;
  hasRole: (role: RoleName) => boolean;
  hasAnyRole: (roles: RoleName[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [session, setSession] = useState<AuthSession | null>(null);
  const [isInitializing, setIsInitializing] = useState(true);
  const sessionRef = useRef<AuthSession | null>(null);
  const refreshPromiseRef = useRef<Promise<AuthSession | null> | null>(null);

  const updateSession = useCallback((next: AuthSession | null) => {
    sessionRef.current = next;
    setSession(next);
    saveStoredSession(next);
  }, []);

  const ensureValidToken = useCallback(async (): Promise<string | null> => {
    const current = sessionRef.current;
    if (!current) return null;

    if (Date.now() < current.expiresAt) {
      return current.accessToken;
    }

    if (!current.refreshToken) {
      updateSession(null);
      return null;
    }

    if (!refreshPromiseRef.current) {
      refreshPromiseRef.current = refreshAccessToken(current.refreshToken)
        .then((refreshed) => {
          updateSession(refreshed);
          return refreshed;
        })
        .catch(() => {
          updateSession(null);
          return null;
        })
        .finally(() => {
          refreshPromiseRef.current = null;
        });
    }

    const refreshed = await refreshPromiseRef.current;
    return refreshed?.accessToken ?? null;
  }, [updateSession]);

  // Configure shared HTTP client with live token provider and 401 handler
  useEffect(() => {
    configureHttpClient(ensureValidToken, () => {
      updateSession(null);
    });
  }, [ensureValidToken, updateSession]);

  // Hydrate persisted session on startup
  useEffect(() => {
    let active = true;
    async function hydrate() {
      const stored = loadStoredSession();
      if (!stored) {
        if (active) setIsInitializing(false);
        return;
      }

      sessionRef.current = stored;
      if (Date.now() < stored.expiresAt) {
        if (active) {
          setSession(stored);
          setIsInitializing(false);
        }
        return;
      }

      if (stored.refreshToken) {
        try {
          const refreshed = await refreshAccessToken(stored.refreshToken);
          if (active) updateSession(refreshed);
        } catch {
          if (active) updateSession(null);
        }
      } else {
        if (active) updateSession(null);
      }

      if (active) setIsInitializing(false);
    }

    hydrate();
    return () => {
      active = false;
    };
  }, [updateSession]);

  const login = useCallback(
    async (credentials: LoginCredentials) => {
      const next = await loginWithPassword(credentials);
      updateSession(next);
      return next;
    },
    [updateSession],
  );

  const logout = useCallback(async () => {
    const refreshToken = sessionRef.current?.refreshToken;
    updateSession(null);
    await revokeKeycloakSession(refreshToken);
  }, [updateSession]);

  const startKeycloakRegistration = useCallback(async (redirectPath = '/garages') => {
    const url = await buildKeycloakRegistrationUrl(redirectPath);
    window.location.assign(url);
  }, []);

  const completeOAuthCallback = useCallback(
    async (code: string, state: string | null) => {
      const { session: nextSession, redirectPath } = await exchangeAuthorizationCode(code, state);
      updateSession(nextSession);
      return redirectPath;
    },
    [updateSession],
  );

  const hasRole = useCallback(
    (role: RoleName) => Boolean(session?.user.roles.includes(role)),
    [session],
  );

  const hasAnyRole = useCallback(
    (roles: RoleName[]) => Boolean(session?.user.roles.some((r) => roles.includes(r))),
    [session],
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      session,
      user: session?.user ?? null,
      isAuthenticated: Boolean(session),
      isInitializing,
      login,
      logout,
      startKeycloakRegistration,
      completeOAuthCallback,
      hasRole,
      hasAnyRole,
    }),
    [
      session,
      isInitializing,
      login,
      logout,
      startKeycloakRegistration,
      completeOAuthCallback,
      hasRole,
      hasAnyRole,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside <AuthProvider>');
  }
  return ctx;
}
