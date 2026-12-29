import { useCallback, useEffect, useState } from 'react';
import {
  CheckCircle2,
  CreditCard,
  RefreshCw,
  RotateCcw,
  ShoppingCart,
  Trash2,
  Truck,
  XCircle,
  Zap,
} from 'lucide-react';
import { orderApi, paymentApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type { Cart, Order, OrderAsyncAuditLog, OrderStatus, Payment } from '../types/models';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  ErrorBanner,
  PageHeader,
  Select,
  SkeletonGrid,
} from '../components/ui/Primitives';

const ORDER_TONE: Record<OrderStatus, 'amber' | 'emerald' | 'sky' | 'rose' | 'violet'> = {
  PENDING: 'amber',
  PAID: 'emerald',
  SHIPPED: 'sky',
  DELIVERED: 'emerald',
  CANCELLED: 'rose',
  REFUNDED: 'violet',
};

export function OrdersPage() {
  const { user, hasRole, hasAnyRole } = useAuth();
  const { notify } = useToast();

  const [tab, setTab] = useState<'orders' | 'cart' | 'payments' | 'audit'>('orders');
  const [orders, setOrders] = useState<Order[]>([]);
  const [cart, setCart] = useState<Cart | null>(null);
  const [payments, setPayments] = useState<Payment[]>([]);
  const [auditLogs, setAuditLogs] = useState<OrderAsyncAuditLog[]>([]);
  const [paymentMethod, setPaymentMethod] = useState<'CARD' | 'WALLET' | 'BANK_TRANSFER'>('CARD');
  const [checkingOut, setCheckingOut] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const isAdmin = hasRole('ADMIN');
  const canDeliver = hasAnyRole(['ADMIN', 'SELLER']);
  const canBuy = hasAnyRole(['ADMIN', 'BUYER']);

  const loadAll = useCallback(async () => {
    if (!user) return;
    setLoading(true);
    setError(null);
    try {
      const ordersPromise = hasAnyRole(['ADMIN', 'SELLER'])
        ? orderApi.listAll()
        : orderApi.listByBuyer(user.id);

      const [ordList, buyerCart, payList, logs] = await Promise.all([
        ordersPromise,
        canBuy ? orderApi.getCart(user.id).catch(() => null) : Promise.resolve(null),
        paymentApi.list().catch(() => []),
        isAdmin ? orderApi.asyncAudit().catch(() => []) : Promise.resolve([]),
      ]);
      setOrders(ordList);
      setCart(buyerCart);
      setPayments(payList);
      setAuditLogs(logs);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load orders.');
    } finally {
      setLoading(false);
    }
  }, [user, hasAnyRole, canBuy, isAdmin]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleCheckout = async () => {
    if (!user) return;
    setCheckingOut(true);
    try {
      const res = await orderApi.checkout({
        buyerId: user.id,
        paymentMethod,
        fromCart: true,
      });
      notify(
        'success',
        `Saga Checkout: ${res.sagaOutcome}`,
        `Order #${res.orderId} · Status: ${res.orderStatus}`,
      );
      setTab('orders');
      loadAll();
    } catch (err) {
      notify('error', 'Checkout failed', err instanceof Error ? err.message : 'Saga error');
    } finally {
      setCheckingOut(false);
    }
  };

  const handleRemoveCartItem = async (itemId: number) => {
    if (!user) return;
    try {
      const updated = await orderApi.removeCartItem(user.id, itemId);
      setCart(updated);
      notify('info', 'Item removed from cart');
    } catch (err) {
      notify('error', 'Remove failed', err instanceof Error ? err.message : 'Error');
    }
  };

  const handleDeliver = async (orderId: number) => {
    try {
      await orderApi.deliver(orderId);
      notify('success', `Order #${orderId} delivered`, 'Published order.delivered event to RabbitMQ.');
      loadAll();
    } catch (err) {
      notify('error', 'Delivery update failed', err instanceof Error ? err.message : 'Error');
    }
  };

  const handleCancelOrder = async (orderId: number) => {
    const reason = window.prompt('Reason for order cancellation & refund:', 'Customer request');
    if (!reason) return;
    try {
      await orderApi.cancelFull(orderId, reason);
      notify('info', `Order #${orderId} cancelled`, 'Stock released & refund compensation triggered.');
      loadAll();
    } catch (err) {
      notify('error', 'Cancellation failed', err instanceof Error ? err.message : 'Error');
    }
  };

  const handleRefundPayment = async (paymentId: number) => {
    try {
      await paymentApi.refund(paymentId);
      notify('success', `Payment #${paymentId} refunded`);
      loadAll();
    } catch (err) {
      notify('error', 'Refund failed', err instanceof Error ? err.message : 'Error');
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Order Saga · OpenFeign · RabbitMQ · Payments"
        title="Orders, Cart & Payments"
        description="Full Saga checkout across UserNet, Listings, and Payment with Resilience4j retries and RabbitMQ event auditing."
        actions={
          <Button variant="secondary" size="sm" onClick={loadAll}>
            <RefreshCw className="h-4 w-4" /> Refresh
          </Button>
        }
      />

      {/* Tabs */}
      <div className="mb-6 flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => setTab('orders')}
          className={`rounded-lg px-4 py-2 text-xs font-semibold ${
            tab === 'orders'
              ? 'bg-amber-500 text-slate-950'
              : 'border border-slate-800 bg-[#0c111b] text-slate-300'
          }`}
        >
          Orders ({orders.length})
        </button>
        {canBuy && (
          <button
            type="button"
            onClick={() => setTab('cart')}
            className={`rounded-lg px-4 py-2 text-xs font-semibold ${
              tab === 'cart'
                ? 'bg-amber-500 text-slate-950'
                : 'border border-slate-800 bg-[#0c111b] text-slate-300'
            }`}
          >
            My Cart ({cart?.items?.length ?? 0})
          </button>
        )}
        <button
          type="button"
          onClick={() => setTab('payments')}
          className={`rounded-lg px-4 py-2 text-xs font-semibold ${
            tab === 'payments'
              ? 'bg-amber-500 text-slate-950'
              : 'border border-slate-800 bg-[#0c111b] text-slate-300'
          }`}
        >
          Payments ({payments.length})
        </button>
        {isAdmin && (
          <button
            type="button"
            onClick={() => setTab('audit')}
            className={`rounded-lg px-4 py-2 text-xs font-semibold ${
              tab === 'audit'
                ? 'bg-amber-500 text-slate-950'
                : 'border border-slate-800 bg-[#0c111b] text-slate-300'
            }`}
          >
            Async Audit ({auditLogs.length})
          </button>
        )}
      </div>

      {error && <ErrorBanner message={error} onRetry={loadAll} />}

      {loading ? (
        <SkeletonGrid count={3} />
      ) : tab === 'orders' ? (
        orders.length === 0 ? (
          <EmptyState
            icon={<ShoppingCart className="h-6 w-6" />}
            title="No orders yet"
            description="Add spare parts from the Parts marketplace and run Saga Checkout from your Cart."
          />
        ) : (
          <div className="grid gap-4 md:grid-cols-2">
            {orders.map((o) => (
              <Card key={o.id} className="flex flex-col justify-between gap-4">
                <div>
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-sm font-bold text-white">Order #{o.id}</span>
                    <Badge tone={ORDER_TONE[o.status] || 'slate'}>{o.status}</Badge>
                  </div>
                  <p className="mt-1 font-mono text-[11px] text-slate-500">
                    Buyer: {o.buyerId} · {new Date(o.createdAt).toLocaleString()}
                  </p>
                  <p className="mt-3 font-mono text-2xl font-extrabold tabular-nums text-amber-400">
                    {Number(o.totalAmount).toFixed(2)} TND
                  </p>
                  <div className="mt-3 space-y-1.5">
                    {(o.items || []).map((it, i) => (
                      <div
                        key={it.id || i}
                        className="flex justify-between rounded-lg bg-[#070a10] px-3 py-1.5 text-xs text-slate-300"
                      >
                        <span>
                          {it.titleSnapshot} × {it.quantity}
                        </span>
                        <span className="font-mono">{it.unitPrice} TND</span>
                      </div>
                    ))}
                  </div>
                </div>
                <div className="flex flex-wrap gap-2 border-t border-slate-800/80 pt-3">
                  {canDeliver && o.status === 'PAID' && (
                    <Button size="sm" onClick={() => handleDeliver(o.id)}>
                      <Truck className="h-3.5 w-3.5" /> Mark Delivered
                    </Button>
                  )}
                  {canBuy && (o.status === 'PENDING' || o.status === 'PAID') && (
                    <Button size="sm" variant="danger" onClick={() => handleCancelOrder(o.id)}>
                      <XCircle className="h-3.5 w-3.5" /> Cancel &amp; Compensate
                    </Button>
                  )}
                </div>
              </Card>
            ))}
          </div>
        )
      ) : tab === 'cart' ? (
        !cart || cart.items.length === 0 ? (
          <EmptyState
            icon={<ShoppingCart className="h-6 w-6" />}
            title="Your cart is empty"
            description="Browse the Spare Parts catalog and add parts to trigger a full 3-microservice Saga checkout."
          />
        ) : (
          <Card className="max-w-2xl space-y-4">
            <h3 className="text-lg font-bold text-white">Active Cart (#{cart.id})</h3>
            <div className="space-y-2">
              {cart.items.map((item) => (
                <div
                  key={item.id}
                  className="flex items-center justify-between rounded-xl border border-slate-800 bg-[#070a10] px-4 py-3 text-sm"
                >
                  <div>
                    <p className="font-semibold text-white">Listing #{item.listingId}</p>
                    <p className="text-xs text-slate-400">Quantity: {item.quantity}</p>
                  </div>
                  <Button
                    size="sm"
                    variant="danger"
                    onClick={() => handleRemoveCartItem(item.id)}
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </Button>
                </div>
              ))}
            </div>
            <div className="flex flex-col gap-3 border-t border-slate-800 pt-4 sm:flex-row sm:items-end">
              <div className="flex-1">
                <Select
                  label="Payment Method"
                  value={paymentMethod}
                  onChange={(e) =>
                    setPaymentMethod(e.target.value as 'CARD' | 'WALLET' | 'BANK_TRANSFER')
                  }
                >
                  <option value="CARD">CARD (Credit / Debit)</option>
                  <option value="WALLET">WALLET (AutoHub Balance)</option>
                  <option value="BANK_TRANSFER">BANK_TRANSFER</option>
                </Select>
              </div>
              <Button loading={checkingOut} onClick={handleCheckout}>
                <CheckCircle2 className="h-4 w-4" /> Run Saga Checkout
              </Button>
            </div>
          </Card>
        )
      ) : tab === 'payments' ? (
        payments.length === 0 ? (
          <EmptyState
            icon={<CreditCard className="h-6 w-6" />}
            title="No payments recorded"
            description="Payments appear automatically after checkout or direct processing."
          />
        ) : (
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {payments.map((p) => (
              <Card key={p.id} className="space-y-3">
                <div className="flex items-center justify-between">
                  <span className="font-mono text-sm font-bold text-white">Payment #{p.id}</span>
                  <Badge
                    tone={
                      p.status === 'SUCCESS'
                        ? 'emerald'
                        : p.status === 'FAILED'
                          ? 'rose'
                          : 'amber'
                    }
                  >
                    {p.status}
                  </Badge>
                </div>
                <p className="font-mono text-xl font-extrabold text-white">
                  {p.amount} {p.currency}
                </p>
                <p className="text-xs text-slate-400">
                  Order #{p.orderId} · Method: {p.method}
                </p>
                {p.status === 'SUCCESS' && (
                  <Button size="sm" variant="secondary" onClick={() => handleRefundPayment(p.id)}>
                    <RotateCcw className="h-3.5 w-3.5" /> Refund
                  </Button>
                )}
              </Card>
            ))}
          </div>
        )
      ) : (
        <Card className="overflow-x-auto">
          <div className="mb-3 flex items-center gap-2 text-sm font-bold text-white">
            <Zap className="h-4 w-4 text-amber-400" /> RabbitMQ Async Events Audit Log (ADMIN)
          </div>
          {auditLogs.length === 0 ? (
            <p className="text-xs text-slate-400">No async events processed yet.</p>
          ) : (
            <table className="w-full text-left text-xs">
              <thead className="border-b border-slate-800 text-slate-400">
                <tr>
                  <th className="py-2 pr-4">ID</th>
                  <th className="py-2 pr-4">Event / Key</th>
                  <th className="py-2 pr-4">Order</th>
                  <th className="py-2 pr-4">Status</th>
                  <th className="py-2">Received</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/70">
                {auditLogs.map((l) => (
                  <tr key={l.id}>
                    <td className="py-2 pr-4 font-mono">{l.id}</td>
                    <td className="py-2 pr-4 font-mono text-amber-300">
                      {l.eventType || l.routingKey}
                    </td>
                    <td className="py-2 pr-4 font-mono">{l.orderId ?? '-'}</td>
                    <td className="py-2 pr-4">{l.status || 'PROCESSED'}</td>
                    <td className="py-2 font-mono text-slate-400">
                      {new Date(l.receivedAt).toLocaleString()}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </Card>
      )}
    </div>
  );
}
