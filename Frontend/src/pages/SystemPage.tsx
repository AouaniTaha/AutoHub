import { useCallback, useEffect, useState } from 'react';
import { Activity, ExternalLink, RefreshCw, ShieldCheck } from 'lucide-react';
import { systemApi } from '../api/services';
import { APP_CONFIG } from '../config/env';
import type { CircuitBreakerDetail } from '../types/models';
import { Badge, Button, Card, ErrorBanner, PageHeader } from '../components/ui/Primitives';

export function SystemPage() {
  const [health, setHealth] = useState<Record<string, unknown> | null>(null);
  const [breakers, setBreakers] = useState<Record<string, CircuitBreakerDetail>>({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [h, cb] = await Promise.all([systemApi.health(), systemApi.circuitBreakers()]);
      setHealth(h);
      const raw = (cb as { circuitBreakers?: Record<string, CircuitBreakerDetail> }).circuitBreakers;
      setBreakers(raw || {});
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to fetch Gateway Actuator telemetry.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const discoveryApps =
    ((
      (health?.components as Record<string, Record<string, unknown>> | undefined)?.discoveryComposite
        ?.components as Record<string, Record<string, unknown>> | undefined
    )?.eureka?.details as { applications?: Record<string, number> } | undefined)?.applications || {};

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Spring Cloud Observability (ADMIN)"
        title="Platform Telemetry & Resilience4j"
        description="Live Gateway Actuator status, Eureka service registry counts, and Circuit Breaker states."
        actions={
          <Button variant="secondary" size="sm" onClick={load} loading={loading}>
            <RefreshCw className="h-4 w-4" /> Refresh Telemetry
          </Button>
        }
      />

      {error && <ErrorBanner message={error} onRetry={load} />}

      {/* Infrastructure Links */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {[
          { label: 'Unified Swagger UI', url: `${APP_CONFIG.gatewayUrl}/swagger-ui.html`, sub: 'Port 8090' },
          { label: 'Eureka Server 1', url: APP_CONFIG.eureka1Url, sub: 'Port 8761' },
          { label: 'Keycloak Admin', url: APP_CONFIG.keycloakUrl, sub: 'Port 8180' },
          { label: 'RabbitMQ Console', url: APP_CONFIG.rabbitmqUrl, sub: 'Port 15672' },
        ].map((link) => (
          <a key={link.label} href={link.url} target="_blank" rel="noreferrer" className="block">
            <Card className="transition hover:border-amber-500/40">
              <div className="flex items-center justify-between">
                <p className="text-sm font-bold text-white">{link.label}</p>
                <ExternalLink className="h-4 w-4 text-amber-400" />
              </div>
              <p className="mt-1 font-mono text-xs text-slate-400">{link.sub}</p>
            </Card>
          </a>
        ))}
      </div>

      {/* Eureka Registered Services */}
      <Card>
        <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-white">
          <ShieldCheck className="h-5 w-5 text-emerald-400" />
          Eureka Registered Applications ({Object.keys(discoveryApps).length})
        </h2>
        <div className="grid gap-3 sm:grid-cols-3 lg:grid-cols-5">
          {Object.entries(discoveryApps).map(([name, count]) => (
            <div
              key={name}
              className="flex items-center justify-between rounded-xl border border-slate-800 bg-[#070a10] px-3.5 py-2.5"
            >
              <span className="font-mono text-xs font-bold text-slate-200">{name}</span>
              <Badge tone="emerald">{count} UP</Badge>
            </div>
          ))}
        </div>
      </Card>

      {/* Circuit Breakers */}
      <Card>
        <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-white">
          <Activity className="h-5 w-5 text-amber-400" />
          Gateway Resilience4j Circuit Breakers
        </h2>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {Object.entries(breakers).map(([name, cb]) => (
            <div
              key={name}
              className="rounded-xl border border-slate-800 bg-[#070a10] p-4 text-xs"
            >
              <div className="flex items-center justify-between">
                <span className="font-mono font-bold text-white">{name}</span>
                <Badge tone={cb.state === 'CLOSED' ? 'emerald' : cb.state === 'OPEN' ? 'rose' : 'amber'}>
                  {cb.state}
                </Badge>
              </div>
              <div className="mt-3 flex justify-between text-slate-400">
                <span>Calls: {cb.bufferedCalls}</span>
                <span>Failed: {cb.failedCalls}</span>
                <span>Rate: {cb.failureRate}</span>
              </div>
            </div>
          ))}
        </div>
      </Card>
    </div>
  );
}
