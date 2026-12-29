import React, { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, RefreshCw, Shield, UserCheck, Users } from 'lucide-react';
import { usernetApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type { UserDashboardResponse, UserProfile, UserRole } from '../types/models';
import { Badge, Button, Card, ErrorBanner, Input, PageHeader, Select } from '../components/ui/Primitives';

export function AccountPage() {
  const { user, session, hasRole } = useAuth();
  const { notify } = useToast();

  const [roles, setRoles] = useState<UserRole[]>([]);
  const [users, setUsers] = useState<UserProfile[]>([]);
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [dashboard, setDashboard] = useState<UserDashboardResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Sync / Create UserNet profile form
  const [firstName, setFirstName] = useState(user?.firstName || '');
  const [lastName, setLastName] = useState(user?.lastName || 'AutoHub');
  const [phoneNumber, setPhoneNumber] = useState('+216 20 000 000');
  const [roleId, setRoleId] = useState('1');
  const [syncing, setSyncing] = useState(false);

  const isAdmin = hasRole('ADMIN');

  const loadAccount = useCallback(async () => {
    if (!user) return;
    setLoading(true);
    setError(null);
    try {
      const [rList, allUsers] = await Promise.all([
        usernetApi.listRoles(),
        usernetApi.listUsers(),
      ]);
      setRoles(rList);
      setUsers(allUsers);
      if (rList.length > 0) setRoleId(String(rList[0].id));

      const matched = allUsers.find(
        (u) => u.email.toLowerCase() === user.email.toLowerCase() || u.uuid === user.id,
      );
      setProfile(matched || null);

      if (matched) {
        usernetApi
          .getDashboard(matched.id)
          .then(setDashboard)
          .catch(() => setDashboard(null));
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to connect to UserNet (.NET) service.');
    } finally {
      setLoading(false);
    }
  }, [user]);

  useEffect(() => {
    loadAccount();
  }, [loadAccount]);

  const handleSyncProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;
    setSyncing(true);
    try {
      const created = await usernetApi.createUser({
        firstName: firstName.trim() || user.username,
        lastName: lastName.trim() || 'User',
        email: user.email,
        password: 'AutoHub#Sync2026',
        phoneNumber: phoneNumber.trim(),
        status: 'ACTIVE',
        roleId: Number(roleId),
      });
      setProfile(created);
      notify('success', 'UserNet profile linked', `Created .NET UserNet profile #${created.id}.`);
      loadAccount();
    } catch (err) {
      notify('error', 'Profile sync failed', err instanceof Error ? err.message : 'Error');
    } finally {
      setSyncing(false);
    }
  };

  if (!user) return null;

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Keycloak Identity & .NET UserNet Shared Microservice"
        title="My Account & Marketplace Profile"
        description="Inspect your active JWT session, link your UserNet (.NET 8) profile, and view aggregated cross-service metrics."
        actions={
          <Button variant="secondary" size="sm" onClick={loadAccount}>
            <RefreshCw className="h-4 w-4" /> Refresh
          </Button>
        }
      />

      {error && <ErrorBanner message={error} onRetry={loadAccount} />}

      <div className="grid gap-6 lg:grid-cols-12">
        {/* Keycloak Identity */}
        <Card className="space-y-4 lg:col-span-5">
          <div className="flex items-center gap-3">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-amber-500/15 text-lg font-extrabold text-amber-400">
              {user.username.slice(0, 2).toUpperCase()}
            </div>
            <div>
              <h2 className="text-lg font-bold text-white">{user.fullName}</h2>
              <p className="text-xs text-slate-400">{user.email}</p>
            </div>
          </div>

          <div className="space-y-2 rounded-xl border border-slate-800 bg-[#070a10] p-3.5 text-xs">
            <div className="flex justify-between gap-2">
              <span className="text-slate-500">Username</span>
              <span className="font-mono text-slate-200">{user.username}</span>
            </div>
            <div className="flex justify-between gap-2">
              <span className="text-slate-500">Keycloak UUID (sub)</span>
              <span className="truncate font-mono text-amber-300">{user.id}</span>
            </div>
            <div className="flex justify-between gap-2">
              <span className="text-slate-500">Token Expires</span>
              <span className="font-mono text-slate-200">
                {session ? new Date(session.expiresAt).toLocaleTimeString() : '-'}
              </span>
            </div>
          </div>

          <div>
            <p className="mb-2 flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-slate-400">
              <Shield className="h-3.5 w-3.5 text-amber-400" /> Granted Keycloak Roles
            </p>
            <div className="flex flex-wrap gap-1.5">
              {user.roles.map((r) => (
                <Badge key={r} tone="amber">
                  {r}
                </Badge>
              ))}
            </div>
          </div>
        </Card>

        {/* UserNet (.NET) Profile & Sync */}
        <Card className="lg:col-span-7">
          <h2 className="flex items-center gap-2 text-lg font-bold text-white">
            <UserCheck className="h-5 w-5 text-amber-400" />
            UserNet (.NET 8) Marketplace Profile
          </h2>

          {loading ? (
            <p className="mt-4 text-sm text-slate-400">Loading UserNet profile...</p>
          ) : profile ? (
            <div className="mt-4 space-y-4">
              <div className="flex items-center justify-between rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-4 py-3 text-xs text-emerald-200">
                <span className="inline-flex items-center gap-2 font-semibold">
                  <CheckCircle2 className="h-4 w-4 text-emerald-400" />
                  Synced with UserNet (.NET MySQL) — User ID #{profile.id}
                </span>
                <Badge tone="emerald">{profile.status || 'ACTIVE'}</Badge>
              </div>

              {dashboard && (
                <div className="grid grid-cols-3 gap-3">
                  <div className="rounded-xl border border-slate-800 bg-[#070a10] p-3">
                    <p className="text-xs text-slate-500">Vehicles</p>
                    <p className="mt-1 font-mono text-xl font-extrabold text-white">
                      {dashboard.vehicles.length}
                    </p>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-[#070a10] p-3">
                    <p className="text-xs text-slate-500">Active Orders</p>
                    <p className="mt-1 font-mono text-xl font-extrabold text-white">
                      {dashboard.totalActiveOrders}
                    </p>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-[#070a10] p-3">
                    <p className="text-xs text-slate-500">Listings</p>
                    <p className="mt-1 font-mono text-xl font-extrabold text-white">
                      {dashboard.totalListings}
                    </p>
                  </div>
                </div>
              )}
            </div>
          ) : (
            <form onSubmit={handleSyncProfile} className="mt-4 space-y-4">
              <p className="text-xs text-slate-400">
                Your Keycloak account isn&apos;t linked to a UserNet (.NET) record yet. Create it in one
                click to unlock cross-service dashboards and seller reputation.
              </p>
              <div className="grid gap-3 sm:grid-cols-2">
                <Input
                  label="First Name"
                  value={firstName}
                  onChange={(e) => setFirstName(e.target.value)}
                  required
                />
                <Input
                  label="Last Name"
                  value={lastName}
                  onChange={(e) => setLastName(e.target.value)}
                  required
                />
              </div>
              <div className="grid gap-3 sm:grid-cols-2">
                <Input
                  label="Phone"
                  value={phoneNumber}
                  onChange={(e) => setPhoneNumber(e.target.value)}
                />
                <Select label="UserNet Role" value={roleId} onChange={(e) => setRoleId(e.target.value)}>
                  {roles.map((r) => (
                    <option key={r.id} value={r.id}>
                      {r.name}
                    </option>
                  ))}
                </Select>
              </div>
              <Button type="submit" loading={syncing}>
                Provision UserNet Profile
              </Button>
            </form>
          )}
        </Card>
      </div>

      {/* Admin UserNet Directory */}
      {isAdmin && users.length > 0 && (
        <Card className="overflow-x-auto">
          <h3 className="mb-3 flex items-center gap-2 text-base font-bold text-white">
            <Users className="h-4 w-4 text-amber-400" />
            UserNet Directory ({users.length} accounts)
          </h3>
          <table className="w-full text-left text-xs">
            <thead className="border-b border-slate-800 text-slate-400">
              <tr>
                <th className="py-2 pr-4">ID</th>
                <th className="py-2 pr-4">Name</th>
                <th className="py-2 pr-4">Email</th>
                <th className="py-2 pr-4">UUID</th>
                <th className="py-2">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/70">
              {users.map((u) => (
                <tr key={u.id}>
                  <td className="py-2 pr-4 font-mono">{u.id}</td>
                  <td className="py-2 pr-4 font-semibold text-white">
                    {u.firstName} {u.lastName}
                  </td>
                  <td className="py-2 pr-4 text-slate-300">{u.email}</td>
                  <td className="py-2 pr-4 font-mono text-slate-500">{u.uuid}</td>
                  <td className="py-2">
                    <Badge tone="emerald">{u.status || 'ACTIVE'}</Badge>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
    </div>
  );
}
