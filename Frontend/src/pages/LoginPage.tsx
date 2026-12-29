import React, { useState } from 'react';
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom';
import { Eye, EyeOff, KeyRound, Lock, ShieldCheck, Wrench } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { Button, Card, Input } from '../components/ui/Primitives';

const DEMO_ACCOUNTS = [
  { label: 'Admin', username: 'admin', password: 'admin', roles: 'ADMIN · GARAGE · BUYER · SELLER' },
  { label: 'Garage Owner', username: 'garage', password: 'garage', roles: 'GARAGE · MECHANIC' },
  { label: 'Buyer', username: 'buyer', password: 'buyer123', roles: 'BUYER · CUSTOMER' },
  { label: 'Seller', username: 'seller', password: 'seller123', roles: 'SELLER · USER' },
];

export function LoginPage() {
  const { isAuthenticated, login } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const redirect = searchParams.get('redirect') || '/garages';

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (isAuthenticated) {
    return <Navigate to={redirect} replace />;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    if (!username.trim() || !password) {
      setError('Please enter both your username and password.');
      return;
    }

    setSubmitting(true);
    try {
      const session = await login({ username, password });
      notify('success', `Welcome back, ${session.user.username}!`, `Roles: ${session.user.roles.join(', ')}`);
      navigate(redirect, { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Authentication failed.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto grid max-w-4xl gap-8 py-6 lg:grid-cols-12 lg:items-center">
      {/* Left Brand Panel */}
      <div className="space-y-5 lg:col-span-5">
        <div className="inline-flex h-12 w-12 items-center justify-center rounded-2xl bg-amber-500 text-slate-950 shadow-lg shadow-amber-500/20">
          <Wrench className="h-6 w-6" />
        </div>
        <h1 className="text-3xl font-extrabold tracking-tight text-white">
          Sign in to <span className="text-amber-400">AutoHub</span>
        </h1>
        <p className="text-sm leading-relaxed text-slate-400">
          Authenticate via Keycloak OAuth2 to book certified workshops, manage vehicles, place
          spare-part orders, and access your personalized dashboard.
        </p>

        {/* Quick Demo Switcher */}
        <div className="rounded-2xl border border-slate-800 bg-[#0c111b] p-4">
          <p className="mb-3 flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-amber-400">
            <KeyRound className="h-3.5 w-3.5" />
            Quick Fill Keycloak Realm Accounts
          </p>
          <div className="grid gap-2">
            {DEMO_ACCOUNTS.map((acc) => (
              <button
                key={acc.username}
                type="button"
                onClick={() => {
                  setUsername(acc.username);
                  setPassword(acc.password);
                  setError(null);
                }}
                className="flex items-center justify-between rounded-xl border border-slate-800/90 bg-[#070a10] px-3 py-2 text-left transition hover:border-amber-500/40 hover:bg-slate-900"
              >
                <div>
                  <p className="text-xs font-bold text-white">{acc.label}</p>
                  <p className="font-mono text-[10px] text-slate-400">{acc.roles}</p>
                </div>
                <span className="font-mono text-[11px] text-amber-400">{acc.username}</span>
              </button>
            ))}
          </div>
        </div>
      </div>

      {/* Right Login Card */}
      <div className="lg:col-span-7">
        <Card className="p-6 sm:p-8">
          <div className="mb-6 flex items-center justify-between">
            <div>
              <h2 className="text-xl font-bold text-white">Account Sign In</h2>
              <p className="mt-0.5 text-xs text-slate-400">Keycloak Realm: autohub · Client: autohub-client</p>
            </div>
            <ShieldCheck className="h-6 w-6 text-amber-400" />
          </div>

          {error && (
            <div className="mb-5 rounded-xl border border-rose-500/40 bg-rose-950/40 px-4 py-3 text-sm text-rose-200">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4" noValidate>
            <Input
              label="Username"
              placeholder="e.g. admin, buyer, garage"
              autoComplete="username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              required
            />

            <div className="relative">
              <Input
                label="Password"
                type={showPassword ? 'text' : 'password'}
                placeholder="Enter your password"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="pr-10"
                required
              />
              <button
                type="button"
                onClick={() => setShowPassword((v) => !v)}
                className="absolute right-3 top-8 text-slate-400 hover:text-slate-200"
                aria-label={showPassword ? 'Hide password' : 'Show password'}
              >
                {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>

            <Button type="submit" size="lg" loading={submitting} className="mt-2 w-full">
              <Lock className="h-4 w-4" />
              Sign In with Keycloak
            </Button>
          </form>

          <div className="mt-6 border-t border-slate-800 pt-5 text-center text-xs text-slate-400">
            New to AutoHub?{' '}
            <Link to="/register" className="font-semibold text-amber-400 hover:text-amber-300">
              Create an account
            </Link>
          </div>
        </Card>
      </div>
    </div>
  );
}
