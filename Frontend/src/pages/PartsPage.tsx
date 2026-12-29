import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { MapPin, Package, Plus, Search, ShoppingCart } from 'lucide-react';
import { listingsApi, orderApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type { Listing, ListingEtat, ListingType } from '../types/models';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  ErrorBanner,
  Input,
  Modal,
  PageHeader,
  Select,
  SkeletonGrid,
} from '../components/ui/Primitives';

export function PartsPage() {
  const { user, hasAnyRole } = useAuth();
  const { notify } = useToast();

  const [listings, setListings] = useState<Listing[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [categorie, setCategorie] = useState('');
  const [etat, setEtat] = useState('');
  const [prixMax, setPrixMax] = useState('');
  const [ville, setVille] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Create Listing Modal
  const [createOpen, setCreateOpen] = useState(false);
  const [titre, setTitre] = useState('');
  const [newCat, setNewCat] = useState('Freinage');
  const [newEtat, setNewEtat] = useState<ListingEtat>('NEUF');
  const [newType, setNewType] = useState<ListingType>('OEM');
  const [newPrix, setNewPrix] = useState('145');
  const [newStock, setNewStock] = useState('12');
  const [newVille, setNewVille] = useState('Tunis');
  const [saving, setSaving] = useState(false);

  const canCreate = hasAnyRole(['ADMIN', 'SELLER', 'SHOP', 'GARAGE']);

  const fetchListings = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const page = await listingsApi.search({ categorie, etat, prixMax, ville, page: 0, size: 24 });
      setListings(page.content);
      setTotalElements(page.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load spare parts.');
    } finally {
      setLoading(false);
    }
  }, [categorie, etat, prixMax, ville]);

  useEffect(() => {
    fetchListings();
  }, [fetchListings]);

  const handleAddToCart = async (item: Listing) => {
    if (!user) return;
    try {
      await orderApi.addToCart(user.id, item.id, 1);
      notify('success', 'Added to Cart', `${item.titre} added to your Order cart.`);
    } catch (err) {
      notify('error', 'Could not add to cart', err instanceof Error ? err.message : 'Error');
    }
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!user || !titre.trim()) return;
    setSaving(true);
    try {
      await listingsApi.create({
        sellerId: user.id,
        titre: titre.trim(),
        categorie: newCat.trim(),
        etat: newEtat,
        type: newType,
        prix: Number(newPrix),
        stock: Number(newStock),
        ville: newVille.trim(),
        visible: true,
      });
      notify('success', 'Part listing published', `${titre.trim()} is now live in the marketplace.`);
      setCreateOpen(false);
      setTitre('');
      fetchListings();
    } catch (err) {
      notify('error', 'Create failed', err instanceof Error ? err.message : 'Error');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Spare Parts Marketplace (2x Replicas · FirstAvailable LB)"
        title="OEM & Aftermarket Parts"
        description={`Browse ${totalElements} spare-part listings with live stock reservation and direct cart integration.`}
        actions={
          <>
            <Link to="/orders">
              <Button variant="secondary" size="sm">
                <ShoppingCart className="h-4 w-4 text-amber-400" /> View Cart &amp; Orders
              </Button>
            </Link>
            {canCreate && (
              <Button onClick={() => setCreateOpen(true)}>
                <Plus className="h-4 w-4" /> Publish Part
              </Button>
            )}
          </>
        }
      />

      <Card className="mb-6 p-4">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            fetchListings();
          }}
          className="grid gap-3 sm:grid-cols-5 sm:items-end"
        >
          <Input
            label="Category"
            placeholder="Freinage, Filtre..."
            value={categorie}
            onChange={(e) => setCategorie(e.target.value)}
          />
          <Select label="Condition" value={etat} onChange={(e) => setEtat(e.target.value)}>
            <option value="">All Conditions</option>
            <option value="NEUF">NEUF (New)</option>
            <option value="OCCASION">OCCASION (Used)</option>
            <option value="CASSE">CASSE (Salvage)</option>
          </Select>
          <Input
            label="Max Price (TND)"
            type="number"
            placeholder="500"
            value={prixMax}
            onChange={(e) => setPrixMax(e.target.value)}
          />
          <Input
            label="City"
            placeholder="Tunis..."
            value={ville}
            onChange={(e) => setVille(e.target.value)}
          />
          <Button type="submit" className="w-full">
            <Search className="h-4 w-4" /> Filter
          </Button>
        </form>
      </Card>

      {error && <ErrorBanner message={error} onRetry={fetchListings} />}

      {loading ? (
        <SkeletonGrid count={6} />
      ) : listings.length === 0 ? (
        <EmptyState
          icon={<Package className="h-6 w-6" />}
          title="No spare parts match your filters"
          description="Try broadening your search criteria or publish the first spare part."
          action={
            canCreate ? (
              <Button onClick={() => setCreateOpen(true)}>Publish Spare Part</Button>
            ) : undefined
          }
        />
      ) : (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {listings.map((item) => {
            const available = Math.max(0, item.stock - (item.stockReserve || 0));
            return (
              <Card key={item.id} className="flex flex-col justify-between gap-4">
                <div>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex gap-1.5">
                      <Badge tone={item.etat === 'NEUF' ? 'emerald' : 'amber'}>{item.etat}</Badge>
                      <Badge tone="sky">{item.type}</Badge>
                    </div>
                    {item.ville && (
                      <span className="inline-flex items-center gap-1 text-xs text-slate-400">
                        <MapPin className="h-3 w-3 text-amber-400" />
                        {item.ville}
                      </span>
                    )}
                  </div>

                  <h3 className="mt-3 text-base font-bold text-white">{item.titre}</h3>
                  <p className="mt-1 text-xs text-slate-400">Category: {item.categorie}</p>

                  <div className="mt-4 flex items-end justify-between">
                    <span className="font-mono text-xl font-extrabold tabular-nums text-white">
                      {item.prix} <span className="text-xs font-normal text-slate-400">TND</span>
                    </span>
                    <Badge tone={available > 0 ? 'emerald' : 'rose'}>
                      {available} in stock
                    </Badge>
                  </div>
                </div>

                <Button
                  size="sm"
                  disabled={available === 0}
                  onClick={() => handleAddToCart(item)}
                  className="w-full"
                >
                  <ShoppingCart className="h-4 w-4" />
                  {available > 0 ? 'Add to Order Cart' : 'Out of Stock'}
                </Button>
              </Card>
            );
          })}
        </div>
      )}

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Publish Spare Part Listing">
        <form onSubmit={handleCreate} className="space-y-4">
          <Input
            label="Part Title"
            placeholder="Bosch Front Brake Pads Set"
            value={titre}
            onChange={(e) => setTitre(e.target.value)}
            required
          />
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Category"
              value={newCat}
              onChange={(e) => setNewCat(e.target.value)}
              required
            />
            <Input
              label="City"
              value={newVille}
              onChange={(e) => setNewVille(e.target.value)}
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Select
              label="Condition"
              value={newEtat}
              onChange={(e) => setNewEtat(e.target.value as ListingEtat)}
            >
              <option value="NEUF">NEUF</option>
              <option value="OCCASION">OCCASION</option>
              <option value="CASSE">CASSE</option>
            </Select>
            <Select
              label="Type"
              value={newType}
              onChange={(e) => setNewType(e.target.value as ListingType)}
            >
              <option value="OEM">OEM</option>
              <option value="AFTERMARKET">AFTERMARKET</option>
            </Select>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Price (TND)"
              type="number"
              min="1"
              step="0.01"
              value={newPrix}
              onChange={(e) => setNewPrix(e.target.value)}
              required
            />
            <Input
              label="Stock Quantity"
              type="number"
              min="1"
              value={newStock}
              onChange={(e) => setNewStock(e.target.value)}
              required
            />
          </div>
          <div className="flex justify-end gap-2.5 pt-2">
            <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={saving}>
              Publish Listing
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
