import React, { useCallback, useEffect, useState } from 'react';
import { Car, CheckCircle2, Gauge, Plus, ShieldCheck, Trash2, UploadCloud } from 'lucide-react';
import { vehicleApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type { Brand, Vehicle, VehicleModel } from '../types/models';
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

export function VehiclesPage() {
  const { user } = useAuth();
  const { notify } = useToast();

  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [brands, setBrands] = useState<Brand[]>([]);
  const [models, setModels] = useState<VehicleModel[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [vin, setVin] = useState('');
  const [licensePlate, setLicensePlate] = useState('');
  const [mileage, setMileage] = useState('42000');
  const [price, setPrice] = useState('34500');
  const [color, setColor] = useState('Graphite');
  const [modelId, setModelId] = useState('1');
  const [saving, setSaving] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [v, b, m] = await Promise.all([
        vehicleApi.list(),
        vehicleApi.listBrands().catch(() => []),
        vehicleApi.listModels().catch(() => []),
      ]);
      setVehicles(v);
      setBrands(b);
      setModels(m);
      if (m.length > 0) setModelId(String(m[0].id));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load vehicles.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const modelName = (id: number) => {
    const m = models.find((x) => x.id === id);
    if (!m) return `Model #${id}`;
    const b = brands.find((x) => x.id === m.brandId);
    return `${b ? `${b.name} ` : ''}${m.name}${m.modelYear ? ` (${m.modelYear})` : ''}`;
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!vin.trim() || !licensePlate.trim()) return;
    setSaving(true);
    try {
      await vehicleApi.create({
        vin: vin.trim().toUpperCase(),
        licensePlate: licensePlate.trim().toUpperCase(),
        mileage: Number(mileage),
        price: Number(price),
        color: color.trim(),
        available: true,
        ownerUuid: user?.id,
        modelId: Number(modelId),
      });
      notify('success', 'Vehicle added', `${licensePlate.trim().toUpperCase()} added to your fleet.`);
      setCreateOpen(false);
      setVin('');
      setLicensePlate('');
      loadAll();
    } catch (err) {
      notify('error', 'Could not create vehicle', err instanceof Error ? err.message : 'Error');
    } finally {
      setSaving(false);
    }
  };

  const handlePublish = async (v: Vehicle) => {
    try {
      await vehicleApi.publish(v.id);
      notify('success', 'Vehicle published', `${v.licensePlate} is now live.`);
      loadAll();
    } catch (err) {
      notify('error', 'Publish failed', err instanceof Error ? err.message : 'Error');
    }
  };

  const handleInspection = async (v: Vehicle) => {
    try {
      await vehicleApi.bookInspection(v.id);
      notify('success', 'Inspection booked', `Vehicle ${v.licensePlate} sent to Appointment service.`);
      loadAll();
    } catch (err) {
      notify('error', 'Inspection booking failed', err instanceof Error ? err.message : 'Error');
    }
  };

  const handleDelete = async (v: Vehicle) => {
    if (!window.confirm(`Remove vehicle ${v.licensePlate}?`)) return;
    try {
      await vehicleApi.remove(v.id);
      notify('info', 'Vehicle removed');
      setVehicles((prev) => prev.filter((item) => item.id !== v.id));
    } catch (err) {
      notify('error', 'Delete failed', err instanceof Error ? err.message : 'Error');
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Fleet Management (2x Replicas · Random LoadBalancer)"
        title="Vehicles & Technical Inspections"
        description="Manage registered vehicles, publish listings, and trigger workshop inspection bookings across services."
        actions={
          <Button onClick={() => setCreateOpen(true)}>
            <Plus className="h-4 w-4" /> Add Vehicle
          </Button>
        }
      />

      {error && <ErrorBanner message={error} onRetry={loadAll} />}

      {loading ? (
        <SkeletonGrid count={4} />
      ) : vehicles.length === 0 ? (
        <EmptyState
          icon={<Car className="h-6 w-6" />}
          title="No vehicles in fleet"
          description="Register your first vehicle to unlock garage eligibility checks and bookings."
          action={<Button onClick={() => setCreateOpen(true)}>Add Vehicle</Button>}
        />
      ) : (
        <div className="grid gap-5 md:grid-cols-2 lg:grid-cols-3">
          {vehicles.map((v) => (
            <Card key={v.id} className="flex flex-col justify-between gap-4">
              <div>
                <div className="flex items-start justify-between gap-2">
                  <Badge tone={v.available ? 'emerald' : 'amber'}>
                    {v.vehicleStatus || v.status || (v.available ? 'AVAILABLE' : 'RESERVED')}
                  </Badge>
                  <button
                    type="button"
                    onClick={() => handleDelete(v)}
                    className="rounded-lg p-1 text-slate-500 hover:bg-rose-500/15 hover:text-rose-400"
                    title="Delete vehicle"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>

                <h3 className="mt-3 text-lg font-bold text-white">{modelName(v.modelId)}</h3>
                <p className="mt-0.5 font-mono text-xs text-amber-400">{v.licensePlate}</p>
                <p className="mt-1 font-mono text-[11px] text-slate-500">VIN: {v.vin}</p>

                <div className="mt-4 grid grid-cols-2 gap-2 rounded-xl border border-slate-800/80 bg-[#070a10] p-3 text-xs">
                  <div>
                    <p className="text-slate-500">Mileage</p>
                    <p className="mt-0.5 inline-flex items-center gap-1 font-mono font-bold tabular-nums text-white">
                      <Gauge className="h-3.5 w-3.5 text-amber-400" />
                      {v.mileage.toLocaleString()} km
                    </p>
                  </div>
                  <div>
                    <p className="text-slate-500">Price</p>
                    <p className="mt-0.5 font-mono font-bold tabular-nums text-white">
                      {Number(v.price).toLocaleString()} TND
                    </p>
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap gap-2 border-t border-slate-800/80 pt-3">
                <Button size="sm" variant="secondary" onClick={() => handlePublish(v)}>
                  <UploadCloud className="h-3.5 w-3.5" /> Publish
                </Button>
                <Button size="sm" variant="ghost" onClick={() => handleInspection(v)}>
                  <ShieldCheck className="h-3.5 w-3.5 text-amber-400" /> Book Inspection
                </Button>
              </div>
            </Card>
          ))}
        </div>
      )}

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Register a Vehicle">
        <form onSubmit={handleCreate} className="space-y-4">
          <Select label="Brand & Model" value={modelId} onChange={(e) => setModelId(e.target.value)}>
            {models.map((m) => (
              <option key={m.id} value={m.id}>
                {modelName(m.id)}
              </option>
            ))}
          </Select>
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="VIN"
              placeholder="1HGCM82633A004352"
              value={vin}
              onChange={(e) => setVin(e.target.value)}
              required
            />
            <Input
              label="License Plate"
              placeholder="245-TUN-1920"
              value={licensePlate}
              onChange={(e) => setLicensePlate(e.target.value)}
              required
            />
          </div>
          <div className="grid grid-cols-3 gap-3">
            <Input
              label="Mileage (km)"
              type="number"
              min="1"
              value={mileage}
              onChange={(e) => setMileage(e.target.value)}
              required
            />
            <Input
              label="Price (TND)"
              type="number"
              min="1"
              value={price}
              onChange={(e) => setPrice(e.target.value)}
              required
            />
            <Input
              label="Color"
              value={color}
              onChange={(e) => setColor(e.target.value)}
            />
          </div>
          <div className="flex justify-end gap-2.5 pt-2">
            <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={saving}>
              <CheckCircle2 className="h-4 w-4" /> Save Vehicle
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
