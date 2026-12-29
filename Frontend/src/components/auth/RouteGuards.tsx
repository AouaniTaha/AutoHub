import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { ShieldAlert, Loader2 } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import type { RoleName } from '../../types/auth';
import { Button, Card } from '../ui/Primitives';

export function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const { isAuthenticated, isInitializing } = useAuth();
  const location = useLocation();

  if (isInitializing) {
    return (
      <div className="flex min-h-[60vh] flex-col items-center justify-center gap-3 text-slate-400">
        <Loader2 className="h-7 w-7 animate-spin text-amber-400" />
        <p className="text-sm">Verifying Keycloak session...</p>
      </div>
    );
  }

  if (!isAuthenticated) {
    const redirect = encodeURIComponent(location.pathname + location.search);
    return <Navigate to={`/login?redirect=${redirect}`} replace />;
  }

  return <>{children}</>;
}

export function RoleGuard({
  roles,
  children,
}: {
  roles: RoleName[];
  children: React.ReactNode;
}) {
  const { hasAnyRole, user } = useAuth();

  if (!hasAnyRole(roles)) {
    return (
      <div className="mx-auto max-w-lg py-16">
        <Card className="text-center">
          <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-xl border border-rose-500/30 bg-rose-500/10 text-rose-400">
            <ShieldAlert className="h-6 w-6" />
          </div>
          <h2 className="text-lg font-bold text-white">Insufficient Permissions</h2>
          <p className="mt-2 text-sm text-slate-400">
            This section requires one of the following Keycloak roles:{' '}
            <span className="font-mono text-amber-300">{roles.join(', ')}</span>.
            <br />
            Signed in as <span className="font-semibold text-slate-200">{user?.username}</span> (
            {user?.roles.join(', ') || 'no roles'}).
          </p>
          <div className="mt-6">
            <Button variant="secondary" onClick={() => window.history.back()}>
              Go Back
            </Button>
          </div>
        </Card>
      </div>
    );
  }

  return <>{children}</>;
}
