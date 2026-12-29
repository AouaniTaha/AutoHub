import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Wrench,
  ShieldCheck,
  CalendarCheck,
  Car,
  Package,
  MapPin,
  ArrowRight,
  CheckCircle2,
  Gauge,
  Sparkles,
  Clock,
} from 'lucide-react';
import { garageApi, systemApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import type { Garage } from '../types/models';
import { Badge, Button, Card } from '../components/ui/Primitives';

const CAPABILITIES = [
  {
    icon: Wrench,
    title: 'Certified Multi-Brand Garages',
    desc: 'Browse verified workshops by city and vehicle make, with transparent fixed-price service offers and qualified mechanics.',
  },
  {
    icon: CalendarCheck,
    title: 'Smart Workshop Booking',
    desc: 'Real-time vehicle eligibility checks, maintenance recommendations, and full booking lifecycle with reschedule & history tracking.',
  },
  {
    icon: Package,
    title: 'OEM & Aftermarket Parts',
    desc: 'Search live spare-parts inventory with stock reservation, Saga checkout orchestration, and automatic order updates.',
  },
  {
    icon: ShieldCheck,
    title: 'Keycloak OAuth2 & Resilience',
    desc: 'Every request flows through Spring Cloud Gateway with JWT RBAC, Load Balancing, RabbitMQ async events, and Circuit Breakers.',
  },
];

const STEPS = [
  { num: '01', title: 'Find Your Garage', desc: 'Filter certified workshops by city, supported brands, and available services — no login required to browse.' },
  { num: '02', title: 'Sign In & Select Vehicle', desc: 'Authenticate with Keycloak, pick your vehicle from your fleet, and check instant service eligibility.' },
  { num: '03', title: 'Confirm & Track Live', desc: 'Book your mechanic slot or order spare parts with real-time status tracking and transparent pricing.' },
];

export function LandingPage() {
  const { isAuthenticated, user } = useAuth();
  const [garages, setGarages] = useState<Garage[]>([]);
  const [loadingGarages, setLoadingGarages] = useState(true);
  const [gatewayUp, setGatewayUp] = useState<boolean | null>(null);

  useEffect(() => {
    let active = true;
    garageApi
      .list()
      .then((data) => {
        if (active) setGarages(data.slice(0, 6));
      })
      .catch(() => {
        if (active) setGarages([]);
      })
      .finally(() => {
        if (active) setLoadingGarages(false);
      });

    systemApi
      .health()
      .then((h) => {
        if (active) setGatewayUp(h.status === 'UP');
      })
      .catch(() => {
        if (active) setGatewayUp(false);
      });

    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="space-y-16 pb-8">
      {/* Hero */}
      <section className="relative overflow-hidden rounded-3xl border border-slate-800/90 bg-gradient-to-br from-[#0e1525] via-[#0b101b] to-[#070a10] p-8 shadow-2xl sm:p-12 lg:p-16">
        <div className="pointer-events-none absolute -right-24 -top-24 h-80 w-80 rounded-full bg-amber-500/10 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-24 left-1/3 h-72 w-72 rounded-full bg-sky-500/10 blur-3xl" />

        <div className="relative grid gap-10 lg:grid-cols-12 lg:items-center">
          <div className="space-y-6 lg:col-span-7">
            <div className="flex flex-wrap items-center gap-2.5">
              <Badge tone={gatewayUp === false ? 'rose' : 'emerald'}>
                <span
                  className={`h-2 w-2 rounded-full ${
                    gatewayUp === false ? 'bg-rose-400' : 'animate-pulse bg-emerald-400'
                  }`}
                />
                {gatewayUp === false ? 'Gateway Offline' : 'API Gateway Online'}
              </Badge>
              <Badge tone="amber">
                <Sparkles className="h-3 w-3" />
                AutoHub Automotive Platform
              </Badge>
            </div>

            <h1 className="text-4xl font-extrabold tracking-tight text-white sm:text-5xl lg:text-6xl">
              Precision Garage Care.{' '}
              <span className="bg-gradient-to-r from-amber-300 via-amber-400 to-orange-400 bg-clip-text text-transparent">
                Booked in Seconds.
              </span>
            </h1>

            <p className="max-w-xl text-base leading-relaxed text-slate-300 sm:text-lg">
              Discover certified multi-brand automotive workshops, book qualified mechanics for your
              vehicles, and order genuine spare parts — unified through a secure microservices platform.
            </p>

            <div className="flex flex-wrap items-center gap-3 pt-2">
              <Link to="/garages">
                <Button size="lg">
                  Explore Garages
                  <ArrowRight className="h-4 w-4" />
                </Button>
              </Link>
              {isAuthenticated ? (
                <Link to="/appointments">
                  <Button variant="secondary" size="lg">
                    <CalendarCheck className="h-4 w-4 text-amber-400" />
                    My Bookings ({user?.username})
                  </Button>
                </Link>
              ) : (
                <>
                  <Link to="/login">
                    <Button variant="secondary" size="lg">
                      Sign In
                    </Button>
                  </Link>
                  <Link to="/register">
                    <Button variant="ghost" size="lg">
                      Create Account
                    </Button>
                  </Link>
                </>
              )}
            </div>

            <div className="grid grid-cols-3 gap-4 border-t border-slate-800/80 pt-6">
              <div>
                <p className="text-2xl font-extrabold tabular-nums text-white">7</p>
                <p className="text-xs text-slate-400">Live Microservices</p>
              </div>
              <div>
                <p className="text-2xl font-extrabold tabular-nums text-white">OAuth2</p>
                <p className="text-xs text-slate-400">Keycloak RBAC JWT</p>
              </div>
              <div>
                <p className="text-2xl font-extrabold tabular-nums text-white">24/7</p>
                <p className="text-xs text-slate-400">Online Booking &amp; Parts</p>
              </div>
            </div>
          </div>

          {/* Interactive Workshop Card Preview */}
          <div className="lg:col-span-5">
            <div className="rounded-2xl border border-slate-700/70 bg-[#080c14]/95 p-6 shadow-2xl">
              <div className="mb-4 flex items-center justify-between">
                <div className="flex items-center gap-2.5">
                  <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-amber-500/15 text-amber-400">
                    <Gauge className="h-5 w-5" />
                  </div>
                  <div>
                    <p className="text-sm font-bold text-white">Workshop Hub</p>
                    <p className="text-xs text-slate-400">Live Gateway Telemetry</p>
                  </div>
                </div>
                <Badge tone="sky">v1.0</Badge>
              </div>

              <div className="space-y-3">
                {[
                  { label: 'Garage Directory (Public Read)', status: 'Active', icon: Wrench },
                  { label: 'Appointment & Slot Engine', status: 'Synced', icon: Clock },
                  { label: 'Vehicle Fleet & Inspections', status: '2 Replicas', icon: Car },
                  { label: 'Order Saga & Payments', status: 'Protected', icon: CheckCircle2 },
                ].map((row) => {
                  const Icon = row.icon;
                  return (
                    <div
                      key={row.label}
                      className="flex items-center justify-between rounded-xl border border-slate-800/80 bg-slate-900/60 px-3.5 py-2.5"
                    >
                      <div className="flex items-center gap-2.5">
                        <Icon className="h-4 w-4 text-amber-400" />
                        <span className="text-xs font-medium text-slate-200">{row.label}</span>
                      </div>
                      <span className="font-mono text-[11px] font-semibold text-emerald-400">
                        {row.status}
                      </span>
                    </div>
                  );
                })}
              </div>

              <div className="mt-5 rounded-xl border border-amber-500/25 bg-amber-500/5 p-3.5 text-xs text-amber-200/90">
                Browse garages freely without signing in. Sign in with your AutoHub Keycloak account to
                book workshops, manage vehicles, or order parts.
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Featured Garages (Live via Gateway GET /api/garages) */}
      <section>
        <div className="mb-6 flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
          <div>
            <p className="text-xs font-bold uppercase tracking-widest text-amber-400">Live Network</p>
            <h2 className="mt-1 text-2xl font-extrabold text-white">Featured Certified Garages</h2>
            <p className="mt-1 text-sm text-slate-400">
              Loaded directly through API Gateway <span className="font-mono text-slate-300">GET /api/garages</span> — no sign-in needed to browse.
            </p>
          </div>
          <Link to="/garages">
            <Button variant="secondary" size="sm">
              View All Garages
              <ArrowRight className="h-4 w-4" />
            </Button>
          </Link>
        </div>

        {loadingGarages ? (
          <div className="grid gap-4 md:grid-cols-3">
            {[1, 2, 3].map((n) => (
              <div key={n} className="h-44 animate-pulse rounded-2xl border border-slate-800 bg-slate-900/60" />
            ))}
          </div>
        ) : garages.length === 0 ? (
          <Card className="flex flex-col items-center justify-between gap-4 py-10 text-center sm:flex-row sm:text-left">
            <div>
              <h3 className="text-base font-bold text-white">No garages registered yet</h3>
              <p className="mt-1 text-sm text-slate-400">
                Sign in as <span className="font-mono text-amber-300">admin</span> or{' '}
                <span className="font-mono text-amber-300">garage</span> to register the first certified workshop.
              </p>
            </div>
            <Link to={isAuthenticated ? '/garages' : '/login'}>
              <Button>{isAuthenticated ? 'Add First Garage' : 'Sign In to Add Garage'}</Button>
            </Link>
          </Card>
        ) : (
          <div className="grid gap-5 md:grid-cols-2 lg:grid-cols-3">
            {garages.map((g) => (
              <Link key={g.id} to={`/garages/${g.id}`} className="group block">
                <Card className="h-full transition duration-200 hover:-translate-y-0.5 hover:border-amber-500/40">
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-amber-500/10 text-amber-400">
                      <Wrench className="h-5 w-5" />
                    </div>
                    {g.ville && (
                      <Badge tone="slate">
                        <MapPin className="h-3 w-3 text-amber-400" />
                        {g.ville}
                      </Badge>
                    )}
                  </div>
                  <h3 className="mt-4 text-lg font-bold text-white group-hover:text-amber-300">
                    {g.nom}
                  </h3>
                  <p className="mt-1 text-xs text-slate-400">{g.adresse || 'Certified AutoHub Partner'}</p>

                  {g.marques && g.marques.length > 0 && (
                    <div className="mt-4 flex flex-wrap gap-1.5">
                      {g.marques.slice(0, 4).map((m) => (
                        <Badge key={m} tone="sky">
                          {m}
                        </Badge>
                      ))}
                    </div>
                  )}

                  <div className="mt-5 flex items-center justify-between border-t border-slate-800/80 pt-3 text-xs text-slate-400">
                    <span>{g.services?.length ?? 0} services · {g.mechanics?.length ?? 0} mechanics</span>
                    <span className="inline-flex items-center gap-1 font-semibold text-amber-400">
                      View Details <ArrowRight className="h-3.5 w-3.5" />
                    </span>
                  </div>
                </Card>
              </Link>
            ))}
          </div>
        )}
      </section>

      {/* Capabilities */}
      <section>
        <div className="mb-6">
          <p className="text-xs font-bold uppercase tracking-widest text-amber-400">Platform Capabilities</p>
          <h2 className="mt-1 text-2xl font-extrabold text-white">Everything Your Vehicle Needs</h2>
        </div>
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {CAPABILITIES.map((c) => {
            const Icon = c.icon;
            return (
              <Card key={c.title} className="flex flex-col justify-between">
                <div>
                  <div className="mb-4 flex h-10 w-10 items-center justify-center rounded-xl border border-amber-500/25 bg-amber-500/10 text-amber-400">
                    <Icon className="h-5 w-5" />
                  </div>
                  <h3 className="text-base font-bold text-white">{c.title}</h3>
                  <p className="mt-2 text-xs leading-relaxed text-slate-400">{c.desc}</p>
                </div>
              </Card>
            );
          })}
        </div>
      </section>

      {/* How It Works */}
      <section className="rounded-3xl border border-slate-800/90 bg-[#0c111b] p-8 sm:p-10">
        <div className="mb-8 text-center">
          <p className="text-xs font-bold uppercase tracking-widest text-amber-400">Simple Workflow</p>
          <h2 className="mt-1 text-2xl font-extrabold text-white">From Discovery to Workshop Bay in 3 Steps</h2>
        </div>
        <div className="grid gap-6 md:grid-cols-3">
          {STEPS.map((s) => (
            <div key={s.num} className="rounded-2xl border border-slate-800/80 bg-[#070a10]/80 p-6">
              <span className="font-mono text-2xl font-extrabold text-amber-400">{s.num}</span>
              <h3 className="mt-3 text-base font-bold text-white">{s.title}</h3>
              <p className="mt-2 text-xs leading-relaxed text-slate-400">{s.desc}</p>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
