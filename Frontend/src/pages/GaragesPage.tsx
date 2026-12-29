import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, MapPin, Plus, Search, Trash2, Users, Wrench } from 'lucide-react';
import { garageApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type { Garage } from '../types/models';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  ErrorBanner,
  Input,
  Modal,
  PageHeader,
  SkeletonGrid,
} from '../components/ui/Primitives';

export function GaragesPage() {
  const { isAuthenticated, user, hasAnyRole, hasRole } = useAuth();
  const { notify } = useToast();

  const [garages, setGarages] = useState<Garage[]>([]);
  const [villeFilter, setVilleFilter] = useState('');
  const [brandFilter, setBrandFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Create Garage modal state
  const [createOpen, setCreateOpen] = useState(false);
  const [nom, setNom] = useState('');
  const [ville, setVille] = useState('');
  const [adresse, setAdresse] = useState('');
  const [marquesText, setMarquesText] = useState('Toyota, Volkswagen, Peugeot');
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const canCreate = isAuthenticated && hasAnyRole(['ADMIN', 'GARAGE']);
  const canDelete = isAuthenticated && hasRole('ADMIN');

  const fetchGarages = useCallback(async (city?: string) => {
    setLoading(true);
    setError(null);
    try {
      const data = await garageApi.list(city);
      setGarages(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load garages.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchGarages();
  }, [fetchGarages]);

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    fetchGarages(villeFilter);
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);
    if (!nom.trim() || !ville.trim()) {
      setFormError('Garage name and city are required.');
      return;
    }

    const marques = marquesText
      .split(',')
      .map((m) => m.trim())
      .filter(Boolean);

    setSaving(true);
    try {
      await garageApi.create({
        ownerId: user?.id || crypto.randomUUID(),
        nom: nom.trim(),
        ville: ville.trim(),
        adresse: adresse.trim(),
        marques,
      });
      notify('success', 'Garage registered', `${nom.trim()} is now live in the AutoHub directory.`);
      setCreateOpen(false);
      setNom('');
      setVille('');
      setAdresse('');
      fetchGarages(villeFilter);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Could not create garage.');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (g: Garage) => {
    if (!window.confirm(`Delete garage "${g.nom}"? This action cannot be undone.`)) return;
    try {
      await garageApi.remove(g.id);
      notify('info', 'Garage deleted', `${g.nom} has been removed.`);
      setGarages((prev) => prev.filter((item) => item.id !== g.id));
    } catch (err) {
      notify('error', 'Delete failed', err instanceof Error ? err.message : 'Error');
    }
  };

  const filtered = garages.filter((g) => {
    if (!brandFilter.trim()) return true;
    const needle = brandFilter.trim().toLowerCase();
    return (
      g.nom.toLowerCase().includes(needle) ||
      (g.marques || []).some((m) => m.toLowerCase().includes(needle))
    );
  });

  return (
    <div>
      <PageHeader
        eyebrow="Certified Workshop Directory"
        title="AutoHub Garages"
        description="Public read-only workshop lookup routed through the API Gateway. Open any garage to inspect services, mechanics, and book an appointment."
        actions={
          canCreate ? (
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="h-4 w-4" />
              Register Garage
            </Button>
          ) : !isAuthenticated ? (
            <Link to="/login?redirect=/garages">
              <Button variant="secondary" size="sm">
                Sign in to Book or Manage
              </Button>
            </Link>
          ) : null
        }
      />

      {/* Filter Bar */}
      <Card className="mb-6 p-4">
        <form onSubmit={handleSearch} className="grid gap-3 sm:grid-cols-12 sm:items-end">
          <div className="sm:col-span-5">
            <Input
              label="Filter by City (API Query)"
              placeholder="e.g. Tunis, Sousse, Sfax..."
              value={villeFilter}
              onChange={(e) => setVilleFilter(e.target.value)}
            />
          </div>
          <div className="sm:col-span-5">
            <Input
              label="Filter by Brand or Name"
              placeholder="e.g. Toyota, Peugeot, AutoFix..."
              value={brandFilter}
              onChange={(e) => setBrandFilter(e.target.value)}
            />
          </div>
          <div className="flex gap-2 sm:col-span-2">
            <Button type="submit" className="w-full">
              <Search className="h-4 w-4" />
              Search
            </Button>
          </div>
        </form>
      </Card>

      {error && <ErrorBanner message={error} onRetry={() => fetchGarages(villeFilter)} />}

      {loading ? (
        <SkeletonGrid count={6} />
      ) : filtered.length === 0 ? (
        <EmptyState
          icon={<Wrench className="h-6 w-6" />}
          title="No garages found"
          description={
            villeFilter || brandFilter
              ? 'Try clearing your city or brand filters.'
              : 'No garages are registered in the database yet.'
          }
          action={
            canCreate ? (
              <Button onClick={() => setCreateOpen(true)}>
                <Plus className="h-4 w-4" />
                Register First Garage
              </Button>
            ) : undefined
          }
        />
      ) : (
        <div className="grid gap-5 md:grid-cols-2 lg:grid-cols-3">
          {filtered.map((g) => (
            <Card key={g.id} className="flex flex-col justify-between transition hover:border-amber-500/40">
              <div>
                <div className="flex items-start justify-between gap-2">
                  <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-amber-500/10 text-amber-400">
                    <Wrench className="h-5 w-5" />
                  </div>
                  <div className="flex items-center gap-1.5">
                    {g.ville && (
                      <Badge tone="slate">
                        <MapPin className="h-3 w-3 text-amber-400" />
                        {g.ville}
                      </Badge>
                    )}
                    {canDelete && (
                      <button
                        type="button"
                        onClick={() => handleDelete(g)}
                        className="rounded-lg p-1.5 text-slate-500 transition hover:bg-rose-500/15 hover:text-rose-400"
                        title="Delete garage (ADMIN)"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    )}
                  </div>
                </div>

                <h3 className="mt-4 text-lg font-bold text-white">{g.nom}</h3>
                <p className="mt-1 text-xs text-slate-400">{g.adresse || 'Address available on booking'}</p>

                <div className="mt-4 flex flex-wrap gap-1.5">
                  {(g.marques || []).length > 0 ? (
                    g.marques.map((brand) => (
                      <Badge key={brand} tone="sky">
                        {brand}
                      </Badge>
                    ))
                  ) : (
                    <Badge tone="slate">Multi-Brand</Badge>
                  )}
                </div>
              </div>

              <div className="mt-5 flex items-center justify-between border-t border-slate-800/80 pt-4">
                <div className="flex items-center gap-3 text-xs text-slate-400">
                  <span>{g.services?.length ?? 0} services</span>
                  <span className="inline-flex items-center gap-1">
                    <Users className="h-3.5 w-3.5" />
                    {g.mechanics?.length ?? 0}
                  </span>
                </div>
                <Link to={`/garages/${g.id}`}>
                  <Button variant="secondary" size="sm">
                    Open Workshop
                    <ArrowRight className="h-3.5 w-3.5" />
                  </Button>
                </Link>
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* Create Garage Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Register a New Garage"
        subtitle="Creates a workshop via POST /api/garages through the API Gateway"
      >
        <form onSubmit={handleCreate} className="space-y-4">
          {formError && <ErrorBanner message={formError} />}
          <Input
            label="Garage Name"
            placeholder="e.g. AutoFix Tunis Center"
            value={nom}
            onChange={(e) => setNom(e.target.value)}
            required
          />
          <div className="grid gap-3 sm:grid-cols-2">
            <Input
              label="City (Ville)"
              placeholder="e.g. Tunis"
              value={ville}
              onChange={(e) => setVille(e.target.value)}
              required
            />
            <Input
              label="Street Address"
              placeholder="e.g. 42 Ave Habib Bourguiba"
              value={adresse}
              onChange={(e) => setAdresse(e.target.value)}
            />
          </div>
          <Input
            label="Supported Brands (comma-separated)"
            placeholder="Toyota, Volkswagen, Peugeot"
            value={marquesText}
            onChange={(e) => setMarquesText(e.target.value)}
            hint="Used for live vehicle eligibility checks during workshop booking."
          />
          <div className="flex justify-end gap-2.5 pt-2">
            <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={saving}>
              Create Garage
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
