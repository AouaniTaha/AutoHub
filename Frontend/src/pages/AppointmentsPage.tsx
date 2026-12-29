import React, { useCallback, useEffect, useState } from 'react';
import {
  CalendarCheck,
  CheckCircle2,
  Clock,
  History,
  Plus,
  RefreshCw,
  XCircle,
} from 'lucide-react';
import { appointmentApi, vehicleApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type { Appointment, AppointmentHistory, AppointmentStatus, Vehicle } from '../types/models';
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

const STATUS_TONE: Record<AppointmentStatus, 'amber' | 'sky' | 'emerald' | 'rose'> = {
  PENDING: 'amber',
  CONFIRMED: 'sky',
  COMPLETED: 'emerald',
  CANCELLED: 'rose',
};

export function AppointmentsPage() {
  const { user } = useAuth();
  const { notify } = useToast();

  const [appointments, setAppointments] = useState<Appointment[]>([]);
  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Create modal
  const [createOpen, setCreateOpen] = useState(false);
  const [vehicleId, setVehicleId] = useState('1');
  const [garageId, setGarageId] = useState('1');
  const [serviceName, setServiceName] = useState('Periodic Maintenance & Diagnostic');
  const [price, setPrice] = useState('180');
  const [startAt, setStartAt] = useState(() => {
    const d = new Date(Date.now() + 24 * 60 * 60 * 1000);
    d.setMinutes(0, 0, 0);
    return d.toISOString().slice(0, 16);
  });
  const [saving, setSaving] = useState(false);

  // History modal
  const [historyItems, setHistoryItems] = useState<AppointmentHistory[] | null>(null);
  const [historyApptId, setHistoryApptId] = useState<string>('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [appts, vehs] = await Promise.all([
        appointmentApi.list(),
        vehicleApi.list().catch(() => []),
      ]);
      setAppointments(appts);
      setVehicles(vehs);
      if (vehs.length > 0) setVehicleId(String(vehs[0].id));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not load appointments.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;
    setSaving(true);
    try {
      const startIso = new Date(startAt).toISOString();
      const endIso = new Date(new Date(startAt).getTime() + 60 * 60 * 1000).toISOString();
      await appointmentApi.create({
        customerId: user.id,
        vehicleId: Number(vehicleId),
        garageId: Number(garageId),
        serviceName: serviceName.trim(),
        price: Number(price),
        startAt: startIso,
        endAt: endIso,
      });
      notify('success', 'Appointment booked', 'Your workshop booking is now PENDING confirmation.');
      setCreateOpen(false);
      loadData();
    } catch (err) {
      notify('error', 'Booking failed', err instanceof Error ? err.message : 'Error');
    } finally {
      setSaving(false);
    }
  };

  const handleAction = async (
    action: 'confirm' | 'complete' | 'cancel',
    appt: Appointment,
  ) => {
    try {
      if (action === 'confirm') {
        await appointmentApi.confirm(appt.id, user?.id);
        notify('success', 'Appointment confirmed');
      } else if (action === 'complete') {
        await appointmentApi.complete(appt.id, user?.id);
        notify('success', 'Appointment completed', 'Async event published via Outbox → RabbitMQ.');
      } else {
        const reason = window.prompt('Cancellation reason:', 'Schedule change') || 'Cancelled by user';
        await appointmentApi.cancel(appt.id, reason, user?.id);
        notify('info', 'Appointment cancelled');
      }
      loadData();
    } catch (err) {
      notify('error', 'Action failed', err instanceof Error ? err.message : 'Error');
    }
  };

  const openHistory = async (id: string) => {
    setHistoryApptId(id);
    try {
      const data = await appointmentApi.history(id);
      setHistoryItems(data);
    } catch (err) {
      notify('error', 'Could not load history', err instanceof Error ? err.message : 'Error');
    }
  };

  const filtered =
    statusFilter === 'ALL'
      ? appointments
      : appointments.filter((a) => a.status === statusFilter);

  return (
    <div>
      <PageHeader
        eyebrow="Workshop Scheduling"
        title="Appointments & Service Bookings"
        description="Manage workshop reservations, confirm or complete jobs, and inspect Outbox-backed status history."
        actions={
          <>
            <Button variant="secondary" size="sm" onClick={loadData}>
              <RefreshCw className="h-4 w-4" /> Refresh
            </Button>
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="h-4 w-4" /> New Appointment
            </Button>
          </>
        }
      />

      {/* Status Filter Tabs */}
      <div className="mb-6 flex flex-wrap gap-2">
        {['ALL', 'PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED'].map((st) => (
          <button
            key={st}
            type="button"
            onClick={() => setStatusFilter(st)}
            className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold transition ${
              statusFilter === st
                ? 'bg-amber-500 text-slate-950'
                : 'border border-slate-800 bg-[#0c111b] text-slate-300 hover:border-slate-700'
            }`}
          >
            {st}
          </button>
        ))}
      </div>

      {error && <ErrorBanner message={error} onRetry={loadData} />}

      {loading ? (
        <SkeletonGrid count={3} />
      ) : filtered.length === 0 ? (
        <EmptyState
          icon={<CalendarCheck className="h-6 w-6" />}
          title="No appointments found"
          description="Book a workshop visit here or from any garage's service catalog."
          action={
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="h-4 w-4" /> Book Appointment
            </Button>
          }
        />
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {filtered.map((a) => (
            <Card key={a.id} className="flex flex-col justify-between gap-4">
              <div>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <Badge tone={STATUS_TONE[a.status]}>{a.status}</Badge>
                  <span className="font-mono text-xs text-slate-500">#{a.id.slice(0, 8)}</span>
                </div>

                <h3 className="mt-3 text-base font-bold text-white">
                  {a.serviceName || `Workshop Service (Garage #${a.garageId})`}
                </h3>

                <div className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-400">
                  <span className="inline-flex items-center gap-1 tabular-nums">
                    <Clock className="h-3.5 w-3.5 text-amber-400" />
                    {new Date(a.startAt).toLocaleString()}
                  </span>
                  <span>Vehicle #{a.vehicleId}</span>
                  <span>Garage #{a.garageId}</span>
                  {a.price != null && (
                    <span className="font-mono font-bold text-slate-200">{a.price} TND</span>
                  )}
                </div>

                {a.cancelReason && (
                  <p className="mt-2 text-xs text-rose-300">Cancel reason: {a.cancelReason}</p>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-2 border-t border-slate-800/80 pt-3">
                {a.status === 'PENDING' && (
                  <Button size="sm" onClick={() => handleAction('confirm', a)}>
                    <CheckCircle2 className="h-3.5 w-3.5" /> Confirm
                  </Button>
                )}
                {a.status === 'CONFIRMED' && (
                  <Button size="sm" onClick={() => handleAction('complete', a)}>
                    <CheckCircle2 className="h-3.5 w-3.5" /> Complete
                  </Button>
                )}
                {(a.status === 'PENDING' || a.status === 'CONFIRMED') && (
                  <Button size="sm" variant="danger" onClick={() => handleAction('cancel', a)}>
                    <XCircle className="h-3.5 w-3.5" /> Cancel
                  </Button>
                )}
                <Button size="sm" variant="ghost" onClick={() => openHistory(a.id)}>
                  <History className="h-3.5 w-3.5" /> History
                </Button>
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* Create Appointment Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Schedule Workshop Appointment"
        subtitle="Creates an appointment via POST /api/appointments"
      >
        <form onSubmit={handleCreate} className="space-y-4">
          <Select label="Vehicle" value={vehicleId} onChange={(e) => setVehicleId(e.target.value)}>
            {vehicles.length === 0 && <option value="1">Vehicle #1</option>}
            {vehicles.map((v) => (
              <option key={v.id} value={v.id}>
                #{v.id} · {v.licensePlate} ({v.vin})
              </option>
            ))}
          </Select>

          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Garage Numeric ID"
              type="number"
              min="1"
              value={garageId}
              onChange={(e) => setGarageId(e.target.value)}
              required
            />
            <Input
              label="Estimated Price (TND)"
              type="number"
              min="1"
              value={price}
              onChange={(e) => setPrice(e.target.value)}
            />
          </div>

          <Input
            label="Service Description"
            value={serviceName}
            onChange={(e) => setServiceName(e.target.value)}
            required
          />

          <Input
            label="Date & Time"
            type="datetime-local"
            value={startAt}
            onChange={(e) => setStartAt(e.target.value)}
            required
          />

          <div className="flex justify-end gap-2.5 pt-2">
            <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={saving}>
              Book Slot
            </Button>
          </div>
        </form>
      </Modal>

      {/* History Modal */}
      <Modal
        open={historyItems !== null}
        onClose={() => setHistoryItems(null)}
        title="Appointment Status Timeline"
        subtitle={`Appointment #${historyApptId.slice(0, 8)}`}
      >
        {historyItems && historyItems.length === 0 ? (
          <p className="text-sm text-slate-400">No history transitions recorded yet.</p>
        ) : (
          <div className="space-y-2.5">
            {historyItems?.map((h) => (
              <div
                key={h.id}
                className="flex items-center justify-between rounded-xl border border-slate-800 bg-[#070a10] p-3 text-xs"
              >
                <Badge tone={STATUS_TONE[h.status]}>{h.status}</Badge>
                <span className="font-mono text-slate-400">
                  {new Date(h.changedAt).toLocaleString()}
                </span>
              </div>
            ))}
          </div>
        )}
      </Modal>
    </div>
  );
}
