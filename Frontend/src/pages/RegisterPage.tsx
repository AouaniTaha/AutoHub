import { useState } from 'react';
import { Link, Navigate } from 'react-router-dom';
import { ArrowRight, CheckCircle2, ShieldCheck, UserPlus } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { Button, Card } from '../components/ui/Primitives';

export function RegisterPage() {
  const { isAuthenticated, startKeycloakRegistration } = useAuth();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (isAuthenticated) {
    return <Navigate to="/garages" replace />;
  }

  const handleKeycloakRegister = async () => {
    setError(null);
    setLoading(true);
    try {
      await startKeycloakRegistration('/account');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to start Keycloak registration.');
      setLoading(false);
    }
  };

  return (
    <div className="mx-auto max-w-xl py-8">
      <Card className="p-7 sm:p-9">
        <div className="mb-6 flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-amber-500 text-slate-950">
            <UserPlus className="h-5 w-5" />
          </div>
          <div>
            <h1 className="text-2xl font-extrabold text-white">Create Your AutoHub Account</h1>
            <p className="text-xs text-slate-400">Secured by Keycloak OIDC + PKCE (Realm: autohub)</p>
          </div>
        </div>

        <p className="text-sm leading-relaxed text-slate-300">
          AutoHub uses <strong>Keycloak OAuth2 / OpenID Connect (PKCE)</strong> for secure identity
          management. Click below to create your account directly on the Keycloak Identity Provider —
          you will be redirected straight back signed in with default <span className="font-mono text-amber-300">USER / CUSTOMER / BUYER</span> roles.
        </p>

        <div className="my-6 space-y-2.5 rounded-2xl border border-slate-800 bg-[#070a10] p-4 text-xs text-slate-300">
          {[
            'Encrypted credentials stored exclusively in Keycloak (zero plaintext password handling)',
            'Instant JWT access with automatic refresh token rotation',
            'Sync your marketplace profile with UserNet (.NET) right after sign-up',
          ].map((point) => (
            <div key={point} className="flex items-start gap-2.5">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-400" />
              <span>{point}</span>
            </div>
          ))}
        </div>

        {error && (
          <div className="mb-4 rounded-xl border border-rose-500/40 bg-rose-950/40 px-4 py-3 text-sm text-rose-200">
            {error}
          </div>
        )}

        <Button size="lg" loading={loading} onClick={handleKeycloakRegister} className="w-full">
          <ShieldCheck className="h-4 w-4" />
          Continue to Keycloak Registration
          <ArrowRight className="h-4 w-4" />
        </Button>

        <div className="mt-6 border-t border-slate-800 pt-5 text-center text-xs text-slate-400">
          Already have an account?{' '}
          <Link to="/login" className="font-semibold text-amber-400 hover:text-amber-300">
            Sign in here
          </Link>
        </div>
      </Card>
    </div>
  );
}
