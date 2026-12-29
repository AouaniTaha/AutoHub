import { apiRequest } from './httpClient';
import type {
  Appointment,
  AppointmentHistory,
  AppointmentRequest,
  AuditLogEntry,
  BookingResult,
  Brand,
  Cart,
  CheckoutOrderRequest,
  CheckoutOrderResponse,
  CreateUserProfileRequest,
  EligibilityResponse,
  Garage,
  GarageBookRequest,
  GarageCreateRequest,
  GarageRecommendation,
  Listing,
  ListingCreateRequest,
  Mechanic,
  MechanicCreateRequest,
  Order,
  OrderAsyncAuditLog,
  PageResponse,
  Payment,
  PaymentCreateRequest,
  ServiceOffer,
  ServiceOfferRequest,
  SlotAlternative,
  StockReservation,
  UserDashboardResponse,
  UserProfile,
  UserRole,
  Vehicle,
  VehicleCreateRequest,
  VehicleModel,
} from '../types/models';

// ===== GARAGE SERVICE (Public read-only GET via Gateway; writes require JWT) =====
export const garageApi = {
  list: (ville?: string) => {
    const q = ville?.trim() ? `?ville=${encodeURIComponent(ville.trim())}` : '';
    return apiRequest<Garage[]>(`/api/garages${q}`);
  },
  getById: (id: string) => apiRequest<Garage>(`/api/garages/${id}`),
  create: (payload: GarageCreateRequest) =>
    apiRequest<Garage>('/api/garages', { method: 'POST', body: payload }),
  update: (id: string, payload: Partial<GarageCreateRequest>) =>
    apiRequest<Garage>(`/api/garages/${id}`, { method: 'PUT', body: payload }),
  remove: (id: string) => apiRequest<void>(`/api/garages/${id}`, { method: 'DELETE' }),

  listServices: (garageId: string) => apiRequest<ServiceOffer[]>(`/api/garages/${garageId}/services`),
  addService: (garageId: string, payload: ServiceOfferRequest) =>
    apiRequest<ServiceOffer>(`/api/garages/${garageId}/services`, { method: 'POST', body: payload }),
  updateService: (serviceId: string, payload: Partial<ServiceOfferRequest>) =>
    apiRequest<ServiceOffer>(`/api/services/${serviceId}`, { method: 'PUT', body: payload }),
  deleteService: (serviceId: string) =>
    apiRequest<void>(`/api/services/${serviceId}`, { method: 'DELETE' }),

  listMechanics: (garageId: string) => apiRequest<Mechanic[]>(`/api/garages/${garageId}/mechanics`),
  addMechanic: (garageId: string, payload: MechanicCreateRequest) =>
    apiRequest<Mechanic>(`/api/garages/${garageId}/mechanics`, { method: 'POST', body: payload }),
  deleteMechanic: (mechanicId: string) =>
    apiRequest<void>(`/api/mechanics/${mechanicId}`, { method: 'DELETE' }),

  checkEligibility: (garageId: string, vehicleId: number) =>
    apiRequest<EligibilityResponse>(
      `/api/garages/${garageId}/service-eligibility?vehicleId=${vehicleId}`,
    ),
  recommendations: (garageId: string, vehicleId: number) =>
    apiRequest<GarageRecommendation[]>(
      `/api/garages/${garageId}/service-recommendations?vehicleId=${vehicleId}`,
    ),
  bookService: (garageId: string, serviceId: string, vehicleId: number, payload: GarageBookRequest) =>
    apiRequest<BookingResult>(
      `/api/garages/${garageId}/services/${serviceId}/bookings?vehicleId=${vehicleId}`,
      { method: 'POST', body: payload },
    ),
};

// ===== APPOINTMENT SERVICE =====
export const appointmentApi = {
  list: () => apiRequest<Appointment[]>('/api/appointments'),
  create: (payload: AppointmentRequest) =>
    apiRequest<Appointment>('/api/appointments', { method: 'POST', body: payload }),
  confirm: (id: string, changedBy?: string) => {
    const q = changedBy ? `?changedBy=${encodeURIComponent(changedBy)}` : '';
    return apiRequest<Appointment>(`/api/appointments/${id}/confirm${q}`, { method: 'PATCH' });
  },
  complete: (id: string, changedBy?: string) => {
    const q = changedBy ? `?changedBy=${encodeURIComponent(changedBy)}` : '';
    return apiRequest<Appointment>(`/api/appointments/${id}/complete${q}`, { method: 'PATCH' });
  },
  cancel: (id: string, reason: string, changedBy?: string) =>
    apiRequest<Appointment>(`/api/appointments/${id}/cancel`, {
      method: 'PATCH',
      body: { reason, changedBy },
    }),
  reschedule: (id: string, newStartAt: string, newEndAt?: string, changedBy?: string) =>
    apiRequest<Appointment>(`/api/appointments/${id}/reschedule`, {
      method: 'PATCH',
      body: { newStartAt, newEndAt, changedBy },
    }),
  history: (id: string) => apiRequest<AppointmentHistory[]>(`/api/appointments/${id}/history`),
  alternatives: (id: string) => apiRequest<SlotAlternative[]>(`/api/appointments/${id}/alternatives`),
};

// ===== VEHICLE SERVICE =====
export const vehicleApi = {
  list: () => apiRequest<Vehicle[]>('/api/vehicles'),
  listBrands: () => apiRequest<Brand[]>('/api/brands'),
  listModels: () => apiRequest<VehicleModel[]>('/api/models'),
  create: (payload: VehicleCreateRequest) =>
    apiRequest<Vehicle>('/api/vehicles', { method: 'POST', body: payload }),
  publish: (id: number) => apiRequest<Vehicle>(`/api/vehicles/${id}/publish`, { method: 'POST' }),
  withdraw: (id: number) => apiRequest<Vehicle>(`/api/vehicles/${id}/withdraw`, { method: 'POST' }),
  bookInspection: (id: number) =>
    apiRequest<unknown>(`/api/vehicles/${id}/inspection`, { method: 'POST' }),
  remove: (id: number) => apiRequest<void>(`/api/vehicles/${id}`, { method: 'DELETE' }),
};

// ===== LISTINGS (SPARE PARTS) SERVICE =====
export const listingsApi = {
  search: (params: {
    categorie?: string;
    etat?: string;
    prixMax?: string;
    ville?: string;
    page?: number;
    size?: number;
  }) => {
    const query = new URLSearchParams();
    if (params.categorie) query.set('categorie', params.categorie);
    if (params.etat) query.set('etat', params.etat);
    if (params.prixMax) query.set('prixMax', params.prixMax);
    if (params.ville) query.set('ville', params.ville);
    query.set('page', String(params.page ?? 0));
    query.set('size', String(params.size ?? 12));
    return apiRequest<PageResponse<Listing>>(`/api/listings?${query.toString()}`);
  },
  create: (payload: ListingCreateRequest) =>
    apiRequest<Listing>('/api/listings', { method: 'POST', body: payload }),
  remove: (id: number) => apiRequest<void>(`/api/listings/${id}`, { method: 'DELETE' }),
  reservations: () => apiRequest<PageResponse<StockReservation>>('/api/reservations'),
};

// ===== ORDER & CART SERVICE =====
export const orderApi = {
  listAll: () => apiRequest<Order[]>('/api/orders'),
  listByBuyer: (buyerId: string) => apiRequest<Order[]>(`/api/orders/buyer/${buyerId}`),
  getCart: (buyerId: string) => apiRequest<Cart>(`/api/carts/buyer/${buyerId}`),
  addToCart: (buyerId: string, listingId: number, quantity: number) =>
    apiRequest<Cart>(`/api/carts/buyer/${buyerId}/items`, {
      method: 'POST',
      body: { listingId, quantity },
    }),
  removeCartItem: (buyerId: string, itemId: number) =>
    apiRequest<Cart>(`/api/carts/buyer/${buyerId}/items/${itemId}`, { method: 'DELETE' }),
  checkout: (payload: CheckoutOrderRequest) =>
    apiRequest<CheckoutOrderResponse>('/api/orders/checkout', { method: 'POST', body: payload }),
  cancelFull: (orderId: number, reason: string) =>
    apiRequest<unknown>(`/api/orders/${orderId}/cancel-full`, {
      method: 'POST',
      body: { reason },
    }),
  deliver: (orderId: number) =>
    apiRequest<Order>(`/api/orders/${orderId}/deliver`, { method: 'POST' }),
  asyncAudit: () => apiRequest<OrderAsyncAuditLog[]>('/api/orders/async-audit'),
};

// ===== PAYMENT SERVICE =====
export const paymentApi = {
  list: () => apiRequest<Payment[]>('/api/payments'),
  create: (payload: PaymentCreateRequest) =>
    apiRequest<Payment>('/api/payments', { method: 'POST', body: payload }),
  refund: (id: number) => apiRequest<Payment>(`/api/payments/${id}/refund`, { method: 'POST' }),
};

// ===== USERNET (.NET) SERVICE =====
export const usernetApi = {
  listUsers: () => apiRequest<UserProfile[]>('/api/users'),
  getByEmail: (email: string) =>
    apiRequest<UserProfile>(`/api/users/email/${encodeURIComponent(email)}`),
  createUser: (payload: CreateUserProfileRequest) =>
    apiRequest<UserProfile>('/api/users', { method: 'POST', body: payload }),
  listRoles: () => apiRequest<UserRole[]>('/api/roles'),
  getDashboard: (userId: number) =>
    apiRequest<UserDashboardResponse>(`/api/integration/dashboard/${userId}`),
  listAudit: () => apiRequest<AuditLogEntry[]>('/api/integration/audit'),
};

// ===== GATEWAY ACTUATOR =====
export const systemApi = {
  health: () => apiRequest<Record<string, unknown>>('/actuator/health', { skipAuth: true }),
  circuitBreakers: () =>
    apiRequest<Record<string, unknown>>('/actuator/circuitbreakers', { skipAuth: true }),
};
