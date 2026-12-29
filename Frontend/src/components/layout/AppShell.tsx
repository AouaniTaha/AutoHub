import React, { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import {
  Wrench,
  CalendarCheck,
  Car,
  Package,
  ShoppingCart,
  User,
  Activity,
  LogOut,
  LogIn,
  UserPlus,
  Menu,
  X,
  ShieldCheck,
  ExternalLink,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { APP_CONFIG } from '../../config/env';
import { Badge, Button } from '../ui/Primitives';

interface NavItem {
  to: string;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
  authOnly?: boolean;
  adminOnly?: boolean;
}

const NAV_ITEMS: NavItem[] = [
  { to: '/garages', label: 'Garages', icon: Wrench },
  { to: '/appointments', label: 'Bookings', icon: CalendarCheck, authOnly: true },
  { to: '/vehicles', label: 'Vehicles', icon: Car, authOnly: true },
  { to: '/parts', label: 'Parts', icon: Package, authOnly: true },
  { to: '/orders', label: 'Orders', icon: ShoppingCart, authOnly: true },
  { to: '/account', label: 'Account', icon: User, authOnly: true },
  { to: '/system', label: 'System', icon: Activity, authOnly: true, adminOnly: true },
];

export function AppShell({ children }: { children: React.ReactNode }) {
  const { isAuthenticated, user, logout, hasRole } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);

  const visibleNav = NAV_ITEMS.filter((item) => {
    if (item.adminOnly && !hasRole('ADMIN')) return false;
    if (item.authOnly && !isAuthenticated) return false;
    return true;
  });

  const handleLogout = async () => {
    await logout();
    setMobileOpen(false);
    notify('info', 'Signed out', 'Your Keycloak session has been ended.');
    navigate('/');
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#070a10] text-slate-100">
      {/* Top Navbar */}
      <header className="sticky top-0 z-40 border-b border-slate-800/80 bg-[#070a10]/85 backdrop-blur-xl">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
          {/* Brand */}
          <Link to="/" className="flex items-center gap-2.5 group">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-500 text-slate-950 shadow-lg shadow-amber-500/20 transition group-hover:scale-105">
              <Wrench className="h-5 w-5" />
            </div>
            <div className="leading-tight">
              <span className="text-lg font-extrabold tracking-tight text-white">
                Auto<span className="text-amber-400">Hub</span>
              </span>
              <span className="hidden text-[10px] font-semibold uppercase tracking-widest text-slate-400 sm:block">
                Certified Garages &amp; Parts
              </span>
            </div>
          </Link>

          {/* Desktop Navigation */}
          <nav className="hidden items-center gap-1 lg:flex" aria-label="Main navigation">
            {visibleNav.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  className={({ isActive }) =>
                    `inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium transition ${
                      isActive
                        ? 'bg-amber-500/15 text-amber-300 ring-1 ring-amber-500/30'
                        : 'text-slate-300 hover:bg-slate-800/70 hover:text-white'
                    }`
                  }
                >
                  <Icon className="h-4 w-4" />
                  {item.label}
                </NavLink>
              );
            })}
          </nav>

          {/* Auth Actions */}
          <div className="hidden items-center gap-3 lg:flex">
            {isAuthenticated && user ? (
              <>
                <Link
                  to="/account"
                  className="flex items-center gap-2.5 rounded-xl border border-slate-800 bg-slate-900/80 px-3 py-1.5 transition hover:border-slate-700"
                >
                  <div className="flex h-7 w-7 items-center justify-center rounded-lg bg-amber-500/15 text-xs font-bold text-amber-300">
                    {user.username.slice(0, 2).toUpperCase()}
                  </div>
                  <div className="text-left leading-tight">
                    <p className="text-xs font-semibold text-white">{user.username}</p>
                    <p className="text-[10px] font-mono text-amber-400">
                      {user.roles.slice(0, 2).join(' · ') || 'MEMBER'}
                    </p>
                  </div>
                </Link>
                <Button variant="ghost" size="sm" onClick={handleLogout} title="Sign Out">
                  <LogOut className="h-4 w-4" />
                  Sign Out
                </Button>
              </>
            ) : (
              <>
                <Link to="/login">
                  <Button variant="ghost" size="sm">
                    <LogIn className="h-4 w-4" />
                    Sign In
                  </Button>
                </Link>
                <Link to="/register">
                  <Button variant="primary" size="sm">
                    <UserPlus className="h-4 w-4" />
                    Create Account
                  </Button>
                </Link>
              </>
            )}
          </div>

          {/* Mobile Menu Button */}
          <button
            type="button"
            onClick={() => setMobileOpen((v) => !v)}
            className="inline-flex rounded-lg border border-slate-800 p-2 text-slate-300 hover:bg-slate-800 lg:hidden"
            aria-label="Toggle navigation menu"
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>

        {/* Mobile Drawer */}
        {mobileOpen && (
          <div className="border-t border-slate-800 bg-[#0c111b] px-4 py-4 lg:hidden">
            <div className="flex flex-col gap-1">
              {visibleNav.map((item) => {
                const Icon = item.icon;
                return (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    onClick={() => setMobileOpen(false)}
                    className={({ isActive }) =>
                      `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium ${
                        isActive ? 'bg-amber-500/15 text-amber-300' : 'text-slate-300 hover:bg-slate-800'
                      }`
                    }
                  >
                    <Icon className="h-4 w-4" />
                    {item.label}
                  </NavLink>
                );
              })}
            </div>
            <div className="mt-4 border-t border-slate-800 pt-4">
              {isAuthenticated && user ? (
                <div className="flex items-center justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold text-white">{user.fullName}</p>
                    <div className="mt-1 flex flex-wrap gap-1">
                      {user.roles.slice(0, 3).map((r) => (
                        <Badge key={r} tone="amber">
                          {r}
                        </Badge>
                      ))}
                    </div>
                  </div>
                  <Button variant="danger" size="sm" onClick={handleLogout}>
                    <LogOut className="h-4 w-4" />
                    Sign Out
                  </Button>
                </div>
              ) : (
                <div className="grid grid-cols-2 gap-2">
                  <Link to="/login" onClick={() => setMobileOpen(false)}>
                    <Button variant="secondary" className="w-full">
                      Sign In
                    </Button>
                  </Link>
                  <Link to="/register" onClick={() => setMobileOpen(false)}>
                    <Button variant="primary" className="w-full">
                      Register
                    </Button>
                  </Link>
                </div>
              )}
            </div>
          </div>
        )}
      </header>

      {/* Main Content */}
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8 sm:px-6 lg:px-8">{children}</main>

      {/* Footer */}
      <footer className="border-t border-slate-800/80 bg-[#090d16]">
        <div className="mx-auto flex max-w-7xl flex-col justify-between gap-4 px-4 py-6 text-xs text-slate-400 sm:flex-row sm:items-center sm:px-6 lg:px-8">
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-4 w-4 text-amber-400" />
            <span>
              <strong className="text-slate-200">AutoHub</strong> — Spring Cloud Gateway · Keycloak OAuth2 ·
              RabbitMQ · .NET UserNet
            </span>
          </div>
          <div className="flex flex-wrap items-center gap-4">
            <a
              href={`${APP_CONFIG.gatewayUrl}/swagger-ui.html`}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 hover:text-amber-300"
            >
              Swagger API <ExternalLink className="h-3 w-3" />
            </a>
            <a
              href={APP_CONFIG.eureka1Url}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 hover:text-amber-300"
            >
              Eureka <ExternalLink className="h-3 w-3" />
            </a>
            <a
              href={APP_CONFIG.keycloakUrl}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 hover:text-amber-300"
            >
              Keycloak <ExternalLink className="h-3 w-3" />
            </a>
            <a
              href={APP_CONFIG.rabbitmqUrl}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 hover:text-amber-300"
            >
              RabbitMQ <ExternalLink className="h-3 w-3" />
            </a>
          </div>
        </div>
      </footer>
    </div>
  );
}
