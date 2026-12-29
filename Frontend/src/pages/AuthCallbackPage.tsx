import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { AlertCircle, Loader2 } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { Button, Card } from '../components/ui/Primitives';

export function AuthCallbackPage() {
  const [searchParams] = useSearchParams();
  const { completeOAuthCallback } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const code = searchParams.get('code');
    const state = searchParams.get('state');
    const oauthError = searchParams.get('error_description') || searchParams.get('error');

    if (oauthError) {
      setError(oauthError);
      return;
    }

    if (!code) {
      setError('Missing OAuth authorization code from Keycloak.');
      return;
    }

    let active = true;
    completeOAuthCallback(code, state)
      .then((redirectPath) => {
        if (!active) return;
        notify('success', 'Account ready!', 'You are now signed in via Keycloak OIDC.');
        navigate(redirectPath, { replace: true });
      })
      .catch((err) => {
        if (active) setError(err instanceof Error ? err.message : 'Callback failed.');
      });

    return () => {
      active = false;
    };
  }, [searchParams, completeOAuthCallback, notify, navigate]);

  if (error) {
    return (
      <div className="mx-auto max-w-md py-16">
        <Card className="text-center">
          <AlertCircle className="mx-auto mb-3 h-10 w-10 text-rose-400" />
          <h2 className="text-lg font-bold text-white">Authentication Callback Error</h2>
          <p className="mt-2 text-sm text-slate-400">{error}</p>
          <div className="mt-6 flex justify-center gap-3">
            <Link to="/login">
              <Button>Go to Sign In</Button>
            </Link>
            <Link to="/register">
              <Button variant="secondary">Try Again</Button>
            </Link>
          </div>
        </Card>
      </div>
    );
  }

  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center gap-3 text-slate-300">
      <Loader2 className="h-8 w-8 animate-spin text-amber-400" />
      <p className="text-sm font-medium">Completing Keycloak PKCE token exchange...</p>
    </div>
  );
}
