// ===== GARAGE SERVICE =====
export interface Qualification {
  id?: string;
  serviceTypeCode: string;
}

export interface ServiceOffer {
  id: string;
  serviceTypeCode: string;
  nom: string;
  prix: number;
  dureeMin: number;
  active: boolean;
}

export interface Mechanic {
  id: string;
  userId: string;
  nom: string;
  disponible: boolean;
  qualifications: Qualification[];
}

export interface OpeningHours {
  id?: string;
  dayOfWeek: string;
  openTime: string;
  closeTime: string;
}

export interface Garage {
  id: string;
  ownerId: string;
  nom: string;
  ville?: string;
  adresse?: string;
  marques: string[];
  services?: ServiceOffer[];
  mechanics?: Mechanic[];
  openingHours?: OpeningHours[];
}

export interface GarageCreateRequest {
  ownerId: string;
  nom: string;
  ville: string;
  adresse: string;
  marques: string[];
}

export interface ServiceOfferRequest {
  serviceTypeCode: string;
  nom: string;
  prix: number;
  dureeMin: number;
  active: boolean;
}

export interface MechanicCreateRequest {
  userId: string;
  nom: string;
  disponible: boolean;
  qualifications: Qualification[];
}

export interface GarageBookRequest {
  customerId: string;
  mechanicId?: string | null;
  startAt: string; // ISO OffsetDateTime
}

export interface BookingResult {
  appointmentId: string;
  garageId: string;
  serviceId: string;
  vehicleId: number;
  status: string;
  brand: string;
  model: string;
  mechanicId?: string;
  startAt: string;
  endAt: string;
  price: number;
}

export interface EligibilityResponse {
  eligible: boolean;
  garageId: string;
  vehicleId: number;
  brand?: string;
  reason?: string;
}

export interface GarageRecommendation {
  serviceId?: string;
  serviceTypeCode?: string;
  serviceName?: string;
  nom?: string;
  prix?: number;
  dureeMin?: number;
  reason?: string;
}

// ===== APPOINTMENT SERVICE =====
export type AppointmentStatus = 'PENDING' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED';

export interface Appointment {
  id: string;
  customerId: string;
  vehicleId: number;
  garageId: number;
  garageOwnerId?: string;
  serviceId?: number;
  serviceName?: string;
  price?: number;
  mechanicId?: number;
  mechanicUserId?: string;
  startAt: string;
  endAt?: string;
  status: AppointmentStatus;
  vehicleVerified: boolean;
  cancelReason?: string;
  rescheduleCount: number;
  orderId?: number;
  partsStatus?: string;
  notice?: string;
}

export interface AppointmentRequest {
  customerId: string;
  vehicleId: number;
  garageId: number;
  serviceId?: number;
  serviceName?: string;
  price?: number;
  startAt: string;
  endAt?: string;
}

export interface AppointmentHistory {
  id: string;
  status: AppointmentStatus;
  changedBy?: string;
  changedAt: string;
}

export interface SlotAlternative {
  startAt: string;
  endAt: string;
  mechanicId?: number;
}

// ===== VEHICLE SERVICE =====
export interface Brand {
  id: number;
  name: string;
  country?: string;
  description?: string;
}

export interface VehicleModel {
  id: number;
  name: string;
  modelYear?: string;
  fuelType?: string;
  transmission?: string;
  engineCapacity?: number;
  brandId?: number;
  brandName?: string;
}

export interface Vehicle {
  id: number;
  vin: string;
  licensePlate: string;
  mileage: number;
  price: number;
  color?: string;
  status?: string;
  description?: string;
  available?: boolean;
  ownerId?: number;
  ownerUuid?: string;
  vehicleStatus?: string;
  inspectionStatus?: string;
  modelId: number;
}

export interface VehicleCreateRequest {
  vin: string;
  licensePlate: string;
  mileage: number;
  price: number;
  color?: string;
  description?: string;
  available?: boolean;
  ownerId?: number;
  ownerUuid?: string;
  modelId: number;
}

// ===== LISTINGS (SPARE PARTS) SERVICE =====
export type ListingEtat = 'NEUF' | 'OCCASION' | 'CASSE';
export type ListingType = 'OEM' | 'AFTERMARKET';

export interface Listing {
  id: number;
  sellerId: string;
  titre: string;
  categorie: string;
  etat: ListingEtat;
  type: ListingType;
  prix: number;
  stock: number;
  stockReserve: number;
  ville?: string;
  visible: boolean;
}

export interface ListingCreateRequest {
  sellerId: string;
  titre: string;
  categorie: string;
  etat: ListingEtat;
  type: ListingType;
  prix: number;
  stock: number;
  ville?: string;
  visible?: boolean;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface StockReservation {
  id: number;
  orderId?: string;
  buyerId?: string;
  quantite: number;
  statut: string;
  expiresAt?: string;
}

// ===== ORDER & CART SERVICE =====
export type OrderStatus = 'PENDING' | 'PAID' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED' | 'REFUNDED';

export interface OrderItem {
  id?: number;
  listingId: number;
  titleSnapshot: string;
  sellerId: string;
  unitPrice: number;
  quantity: number;
  reservationId?: string;
}

export interface OrderStatusHistory {
  id?: number;
  status: OrderStatus;
  changedAt: string;
}

export interface Order {
  id: number;
  buyerId: string;
  totalAmount: number;
  status: OrderStatus;
  createdAt: string;
  items: OrderItem[];
  statusHistory?: OrderStatusHistory[];
}

export interface CartItem {
  id: number;
  listingId: number;
  quantity: number;
}

export interface Cart {
  id: number;
  buyerId: string;
  items: CartItem[];
}

export interface CheckoutOrderRequest {
  buyerId: string;
  paymentMethod: 'CARD' | 'WALLET' | 'BANK_TRANSFER';
  fromCart: boolean;
  items?: Array<{ listingId: number; quantity: number }>;
}

export interface CheckoutOrderResponse {
  orderId: number;
  sagaOutcome: string;
  orderStatus: string;
  paymentStatus?: string;
  totalAmount?: number;
  message?: string;
}

export interface OrderAsyncAuditLog {
  id: number;
  eventType?: string;
  routingKey?: string;
  orderId?: number;
  payload?: string;
  status?: string;
  receivedAt: string;
}

// ===== PAYMENT SERVICE =====
export type PaymentMethod = 'CARD' | 'WALLET' | 'BANK_TRANSFER' | 'CASH';
export type PaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED';

export interface Payment {
  id: number;
  orderId: number;
  buyerId: string;
  amount: number;
  currency: string;
  method: PaymentMethod;
  status: PaymentStatus;
  refundedAmount?: number;
  createdAt?: string;
  refundedAt?: string;
}

export interface PaymentCreateRequest {
  orderId: number;
  buyerId: string;
  amount: number;
  currency: string;
  method: PaymentMethod;
  idempotencyKey: string;
  simulateFailure?: boolean;
  deferProcessing?: boolean;
}

// ===== USERNET (.NET) SERVICE =====
export interface UserRole {
  id: number;
  name: string;
  description?: string;
}

export interface UserProfile {
  id: number;
  uuid: string;
  firstName: string;
  lastName: string;
  email: string;
  phoneNumber?: string;
  status?: string;
  roleId: number;
}

export interface CreateUserProfileRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  phoneNumber?: string;
  status?: string;
  roleId: number;
}

export interface UserDashboardResponse {
  user: UserProfile;
  vehicles: Array<{ id: number; vin?: string; brand?: string; model?: string; status?: string; price?: number }>;
  orders: Array<{ id: number; status?: string; totalAmount?: number; createdAt?: string; itemCount: number }>;
  listings: Array<{ id: number; titre?: string; categorie?: string; prix?: number; etat?: string }>;
  totalPublishedVehicles: number;
  totalActiveOrders: number;
  totalListings: number;
  totalVehicleValue: number;
  totalOrderValue: number;
}

export interface AuditLogEntry {
  id: number;
  eventType?: string;
  sourceService?: string;
  entityType?: string;
  entityId?: string;
  action?: string;
  timestamp?: string;
}

// ===== ACTUATOR / SYSTEM =====
export interface CircuitBreakerDetail {
  state: 'CLOSED' | 'OPEN' | 'HALF_OPEN' | string;
  failureRate: string;
  bufferedCalls: number;
  failedCalls: number;
  notPermittedCalls: number;
}
