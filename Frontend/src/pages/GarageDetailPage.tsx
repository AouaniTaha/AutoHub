import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  CalendarCheck,
  CheckCircle2,
  Clock,
  MapPin,
  Plus,
  ShieldCheck,
  Sparkles,
  UserCheck,
  Wrench,
} from 'lucide-react';
import { garageApi, vehicleApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type {
  EligibilityResponse,
  Garage,
  GarageRecommendation,
  Mechanic,
  ServiceOffer,
  Vehicle,
} from '../types/models';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  ErrorBanner,
  Input,
  Modal,
  Select,
  SkeletonGrid,
} from '../components/ui/Primitives';

export function GarageDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { isAuthenticated, user, hasAnyRole } = useAuth();
  const { notify } = useToast();

  const [garage, setGarage] = useState<Garage | null>(null);
  const [services, setServices] = useState<ServiceOffer[]>([]);
  const [mechanics, setMechanics] = useState<Mechanic[]>([]);
  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Vehicle eligibility check
  const [selectedVehicleId, setSelectedVehicleId] = useState<string>('');
  const [eligibility, setEligibility] = useState<EligibilityResponse | null>(null);
  const [recommendations, setRecommendations] = useState<GarageRecommendation[]>([]);
  const [checkingVehicle, setCheckingVehicle] = useState(false);

  // Booking modal
  const [bookingService, setBookingService] = useState<ServiceOffer | null>(null);
  const [bookVehicleId, setBookVehicleId] = useState('');
  const [bookMechanicId, setBookMechanicId] = useState('');
  const [bookStartAt, setBookStartAt] = useState(() => {
    const d = new Date(Date.now() + 24 * 60 * 60 * 1000);
    d.setMinutes(0, 0, 0);
    return d.toISOString().slice(0, 16);
  });
  const [bookingSubmitting, setBookingSubmitting] = useState(false);

  // Add Service modal
  const [serviceModalOpen, setServiceModalOpen] = useState(false);
  const [svcCode, setSvcCode] = useState('OIL_CHANGE');
  const [svcName, setSvcName] = useState('Full Synthetic Oil Change');
  const [svcPrice, setSvcPrice] = useState('140');
  const [svcDuration, setSvcDuration] = useState('45');
  const [svcSaving, setSvcSaving] = useState(false);

  // Add Mechanic modal
  const [mechModalOpen, setMechModalOpen] = useState(false);
  const [mechName, setMechName] = useState('');
  const [mechQuals, setMechQuals] = useState('OIL_CHANGE, BRAKE_SERVICE');
  const [mechSaving, setMechSaving] = useState(false);

  const canManage = isAuthenticated && hasAnyRole(['ADMIN', 'GARAGE']);

  const loadAll = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      const [g, svcs, mechs] = await Promise.all([
        garageApi.getById(id),
        garageApi.listServices(id),
        garageApi.listMechanics(id),
      ]);
      setGarage(g);
      setServices(svcs);
      setMechanics(mechs);

      if (isAuthenticated) {
        vehicleApi
          .list()
          .then((v) => {
            setVehicles(v);
            if (v.length > 0) {
              setSelectedVehicleId(String(v[0].id));
              setBookVehicleId(String(v[0].id));
            }
          })
          .catch(() => {});
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load garage details.');
    } finally {
      setLoading(false);
    }
  }, [id, isAuthenticated]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleCheckEligibility = async () => {
    if (!id || !selectedVehicleId) return;
    setCheckingVehicle(true);
    try {
      const [elig, recs] = await Promise.all([
        garageApi.checkEligibility(id, Number(selectedVehicleId)),
        garageApi.recommendations(id, Number(selectedVehicleId)).catch(() => []),
      ]);
      setEligibility(elig);
      setRecommendations(recs);
    } catch (err) {
      notify('error', 'Eligibility check failed', err instanceof Error ? err.message : 'Error');
    } finally {
      setCheckingVehicle(false);
    }
  };

  const handleBookService = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!id || !bookingService || !bookVehicleId || !user) return;
    setBookingSubmitting(true);
    try {
      const isoStart = new Date(bookStartAt).toISOString();
      const res = await garageApi.bookService(id, bookingService.id, Number(bookVehicleId), {
        customerId: user.id,
        mechanicId: bookMechanicId || null,
        startAt: isoStart,
      });
      notify(
        'success',
        'Workshop Booking Confirmed!',
        `Appointment ${res.appointmentId.slice(0, 8)} · ${res.brand} ${res.model} (${res.price} TND)`,
      );
      setBookingService(null);
    } catch (err) {
      notify('error', 'Booking failed', err instanceof Error ? err.message : 'Could not complete booking.');
    } finally {
      setBookingSubmitting(false);
    }
  };

  const handleAddService = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!id) return;
    setSvcSaving(true);
    try {
      await garageApi.addService(id, {
        serviceTypeCode: svcCode.trim().toUpperCase(),
        nom: svcName.trim(),
        prix: Number(svcPrice),
        dureeMin: Number(svcDuration),
        active: true,
      });
      notify('success', 'Service added', `${svcName.trim()} is now bookable.`);
      setServiceModalOpen(false);
      loadAll();
    } catch (err) {
      notify('error', 'Could not add service', err instanceof Error ? err.message : 'Error');
    } finally {
      setSvcSaving(false);
    }
  };

  const handleAddMechanic = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!id || !mechName.trim()) return;
    setMechSaving(true);
    try {
      const qualifications = mechQuals
        .split(',')
        .map((q) => q.trim().toUpperCase())
        .filter(Boolean)
        .map((serviceTypeCode) => ({ serviceTypeCode }));

      await garageApi.addMechanic(id, {
        userId: user?.id || crypto.randomUUID(),
        nom: mechName.trim(),
        disponible: true,
        qualifications,
      });
      notify('success', 'Mechanic added', `${mechName.trim()} joined the workshop team.`);
      setMechModalOpen(false);
      setMechName('');
      loadAll();
    } catch (err) {
      notify('error', 'Could not add mechanic', err instanceof Error ? err.message : 'Error');
    } finally {
      setMechSaving(false);
    }
  };

  if (loading) return <SkeletonGrid count={3} />;
  if (error || !garage) {
    return (
      <div className="space-y-4">
        <Link to="/garages" className="inline-flex items-center gap-1.5 text-xs font-semibold text-amber-400">
          <ArrowLeft className="h-4 w-4" /> Back to Garages
        </Link>
        <ErrorBanner message={error || 'Garage not found.'} onRetry={loadAll} />
      </div>
    );
  }

  return (
    <div className="space-y-8">
      <div>
        <Link
          to="/garages"
          className="mb-4 inline-flex items-center gap-1.5 text-xs font-semibold text-slate-400 transition hover:text-amber-400"
        >
          <ArrowLeft className="h-4 w-4" /> Back to Garage Directory
        </Link>

        {/* Workshop Header Card */}
        <Card className="bg-gradient-to-br from-[#0e1525] to-[#0b101b] p-6 sm:p-8">
          <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-center">
            <div className="space-y-3">
              <div className="flex flex-wrap items-center gap-2">
                <Badge tone="amber">Certified AutoHub Workshop</Badge>
                {garage.ville && (
                  <Badge tone="slate">
                    <MapPin className="h-3 w-3 text-amber-400" />
                    {garage.ville}
                  </Badge>
                )}
              </div>
              <h1 className="text-3xl font-extrabold text-white">{garage.nom}</h1>
              <p className="text-sm text-slate-400">{garage.adresse || 'Verified AutoHub Partner Location'}</p>
              <div className="flex flex-wrap gap-1.5 pt-1">
                {(garage.marques || []).map((m) => (
                  <Badge key={m} tone="sky">
                    {m}
                  </Badge>
                ))}
              </div>
            </div>

            {canManage && (
              <div className="flex flex-wrap gap-2.5">
                <Button variant="secondary" size="sm" onClick={() => setServiceModalOpen(true)}>
                  <Plus className="h-4 w-4" /> Add Service
                </Button>
                <Button variant="secondary" size="sm" onClick={() => setMechModalOpen(true)}>
                  <Plus className="h-4 w-4" /> Add Mechanic
                </Button>
              </div>
            )}
          </div>
        </Card>
      </div>

      {/* Live Vehicle Eligibility & Recommendations (Authenticated) */}
      {isAuthenticated && vehicles.length > 0 && (
        <Card className="border-amber-500/25 bg-amber-500/[0.03]">
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
            <div className="flex-1">
              <p className="mb-1 flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-amber-400">
                <Sparkles className="h-3.5 w-3.5" /> Live Cross-Microservice Vehicle Check (Garage → Vehicle)
              </p>
              <Select
                label="Check Eligibility for Your Vehicle"
                value={selectedVehicleId}
                onChange={(e) => setSelectedVehicleId(e.target.value)}
              >
                {vehicles.map((v) => (
                  <option key={v.id} value={v.id}>
                    #{v.id} · {v.licensePlate} (VIN: {v.vin}) — {v.mileage.toLocaleString()} km
                  </option>
                ))}
              </Select>
            </div>
            <Button loading={checkingVehicle} onClick={handleCheckEligibility}>
              <ShieldCheck className="h-4 w-4" /> Check Eligibility
            </Button>
          </div>

          {eligibility && (
            <div className="mt-4 rounded-xl border border-slate-800 bg-[#070a10] p-4">
              <div className="flex items-center gap-2">
                <Badge tone={eligibility.eligible ? 'emerald' : 'rose'}>
                  {eligibility.eligible ? 'Vehicle Eligible' : 'Brand Not Supported'}
                </Badge>
                {eligibility.brand && <span className="text-xs text-slate-300">Brand: {eligibility.brand}</span>}
                {eligibility.reason && <span className="text-xs text-slate-400">{eligibility.reason}</span>}
              </div>
              {recommendations.length > 0 && (
                <div className="mt-3 grid gap-2 sm:grid-cols-2">
                  {recommendations.map((rec, i) => (
                    <div key={i} className="rounded-lg border border-slate-800 bg-slate-900/60 p-2.5 text-xs">
                      <p className="font-semibold text-white">{rec.serviceName || rec.nom || rec.serviceTypeCode}</p>
                      {rec.reason && <p className="mt-0.5 text-slate-400">{rec.reason}</p>}
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}
        </Card>
      )}

      {/* Services & Mechanics */}
      <div className="grid gap-6 lg:grid-cols-12">
        {/* Services Catalog */}
        <div className="space-y-4 lg:col-span-8">
          <h2 className="text-lg font-bold text-white">Workshop Service Offers ({services.length})</h2>
          {services.length === 0 ? (
            <EmptyState
              icon={<Wrench className="h-5 w-5" />}
              title="No service offers listed yet"
              description="Garage owners and admins can add fixed-price service offers."
              action={
                canManage ? (
                  <Button size="sm" onClick={() => setServiceModalOpen(true)}>
                    <Plus className="h-4 w-4" /> Add Service Offer
                  </Button>
                ) : undefined
              }
            />
          ) : (
            <div className="grid gap-4 sm:grid-cols-2">
              {services.map((s) => (
                <Card key={s.id} className="flex flex-col justify-between">
                  <div>
                    <div className="flex items-center justify-between gap-2">
                      <Badge tone="amber">{s.serviceTypeCode}</Badge>
                      <Badge tone={s.active ? 'emerald' : 'slate'}>
                        {s.active ? 'Available' : 'Paused'}
                      </Badge>
                    </div>
                    <h3 className="mt-3 text-base font-bold text-white">{s.nom}</h3>
                    <div className="mt-3 flex items-center gap-4 text-xs text-slate-400">
                      <span className="inline-flex items-center gap-1 font-mono text-base font-extrabold tabular-nums text-white">
                        {s.prix} TND
                      </span>
                      <span className="inline-flex items-center gap-1 tabular-nums">
                        <Clock className="h-3.5 w-3.5 text-amber-400" />
                        {s.dureeMin} min
                      </span>
                    </div>
                  </div>
                  <div className="mt-4 pt-3 border-t border-slate-800/80">
                    {isAuthenticated ? (
                      <Button
                        size="sm"
                        className="w-full"
                        disabled={!s.active}
                        onClick={() => setBookingService(s)}
                      >
                        <CalendarCheck className="h-4 w-4" /> Book This Service
                      </Button>
                    ) : (
                      <Link to={`/login?redirect=/garages/${id}`}>
                        <Button variant="secondary" size="sm" className="w-full">
                          Sign In to Book
                        </Button>
                      </Link>
                    )}
                  </div>
                </Card>
              ))}
            </div>
          )}
        </div>

        {/* Mechanics Column */}
        <div className="space-y-4 lg:col-span-4">
          <h2 className="text-lg font-bold text-white">Certified Mechanics ({mechanics.length})</h2>
          {mechanics.length === 0 ? (
            <EmptyState
              icon={<UserCheck className="h-5 w-5" />}
              title="No mechanics listed"
              description="Add qualified workshop technicians."
            />
          ) : (
            <div className="space-y-3">
              {mechanics.map((m) => (
                <Card key={m.id} className="p-4">
                  <div className="flex items-center justify-between gap-2">
                    <p className="font-bold text-white">{m.nom}</p>
                    <Badge tone={m.disponible ? 'emerald' : 'slate'}>
                      {m.disponible ? 'Available' : 'Busy'}
                    </Badge>
                  </div>
                  <div className="mt-3 flex flex-wrap gap-1.5">
                    {(m.qualifications || []).map((q, idx) => (
                      <Badge key={q.id || idx} tone="sky">
                        <CheckCircle2 className="h-3 w-3" />
                        {q.serviceTypeCode}
                      </Badge>
                    ))}
                  </div>
                </Card>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Book Service Modal */}
      <Modal
        open={Boolean(bookingService)}
        onClose={() => setBookingService(null)}
        title={`Book: ${bookingService?.nom ?? ''}`}
        subtitle={`Price: ${bookingService?.prix ?? 0} TND · Duration: ${bookingService?.dureeMin ?? 0} min`}
      >
        <form onSubmit={handleBookService} className="space-y-4">
          <Select
            label="Select Vehicle"
            value={bookVehicleId}
            onChange={(e) => setBookVehicleId(e.target.value)}
            required
          >
            {vehicles.length === 0 && <option value="1">Vehicle #1 (Default)</option>}
            {vehicles.map((v) => (
              <option key={v.id} value={v.id}>
                #{v.id} · {v.licensePlate} ({v.vin})
              </option>
            ))}
          </Select>

          <Select
            label="Preferred Mechanic (Optional)"
            value={bookMechanicId}
            onChange={(e) => setBookMechanicId(e.target.value)}
          >
            <option value="">Any Available Qualified Mechanic</option>
            {mechanics.map((m) => (
              <option key={m.id} value={m.id}>
                {m.nom} {m.disponible ? '(Available)' : '(Busy)'}
              </option>
            ))}
          </Select>

          <Input
            label="Appointment Date & Time"
            type="datetime-local"
            value={bookStartAt}
            onChange={(e) => setBookStartAt(e.target.value)}
            required
          />

          <div className="flex justify-end gap-2.5 pt-2">
            <Button type="button" variant="ghost" onClick={() => setBookingService(null)}>
              Cancel
            </Button>
            <Button type="submit" loading={bookingSubmitting}>
              Confirm Booking
            </Button>
          </div>
        </form>
      </Modal>

      {/* Add Service Modal */}
      <Modal
        open={serviceModalOpen}
        onClose={() => setServiceModalOpen(false)}
        title="Add Workshop Service Offer"
      >
        <form onSubmit={handleAddService} className="space-y-4">
          <Input
            label="Service Type Code"
            placeholder="OIL_CHANGE, BRAKE_SERVICE, DIAGNOSTIC"
            value={svcCode}
            onChange={(e) => setSvcCode(e.target.value)}
            required
          />
          <Input
            label="Service Name"
            placeholder="Full Synthetic Oil Change"
            value={svcName}
            onChange={(e) => setSvcName(e.target.value)}
            required
          />
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Price (TND)"
              type="number"
              min="1"
              step="0.01"
              value={svcPrice}
              onChange={(e) => setSvcPrice(e.target.value)}
              required
            />
            <Input
              label="Duration (Minutes)"
              type="number"
              min="10"
              value={svcDuration}
              onChange={(e) => setSvcDuration(e.target.value)}
              required
            />
          </div>
          <div className="flex justify-end gap-2.5 pt-2">
            <Button type="button" variant="ghost" onClick={() => setServiceModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={svcSaving}>
              Save Service
            </Button>
          </div>
        </form>
      </Modal>

      {/* Add Mechanic Modal */}
      <Modal
        open={mechModalOpen}
        onClose={() => setMechModalOpen(false)}
        title="Add Certified Mechanic"
      >
        <form onSubmit={handleAddMechanic} className="space-y-4">
          <Input
            label="Mechanic Full Name"
            placeholder="e.g. Karim Ben Ali"
            value={mechName}
            onChange={(e) => setMechName(e.target.value)}
            required
          />
          <Input
            label="Qualified Service Codes (comma-separated)"
            placeholder="OIL_CHANGE, BRAKE_SERVICE, DIAGNOSTIC"
            value={mechQuals}
            onChange={(e) => setMechQuals(e.target.value)}
          />
          <div className="flex justify-end gap-2.5 pt-2">
            <Button type="button" variant="ghost" onClick={() => setMechModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={mechSaving}>
              Add Mechanic
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
