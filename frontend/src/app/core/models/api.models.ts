export type UserRole = 'CUSTOMER' | 'COOK' | 'DISPATCHER' | 'COURIER';

export type MenuCategory = 'PIZZA' | 'DRINK' | 'SAUCE';
export type PizzaSize = 'SMALL' | 'MEDIUM' | 'LARGE';
export type DoughThickness = 'THIN' | 'CLASSIC' | 'THICK';
export type PaymentMethod = 'CASH' | 'CARD_ON_DELIVERY';

export type OrderStatus =
  | 'NEW'
  | 'ACCEPTED'
  | 'PREPARING'
  | 'BAKING'
  | 'READY'
  | 'IN_DELIVERY'
  | 'DELIVERED'
  | 'CANCELLED';

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  userId: number;
  role: UserRole;
  fullName: string;
  email: string;
}

export interface LoginRequest {
  login: string;
  password: string;
}

export interface RegistrationRequest {
  fullName: string;
  email: string;
  phone: string;
  login: string;
  password: string;
}

export interface MenuItem {
  id: number;
  name: string;
  category: MenuCategory;
  ingredientsDescription: string;
  basePrice: number;
  requiresBaking: boolean;
  available: boolean;
}

export interface Addon {
  id: number;
  name: string;
  price: number;
  available: boolean;
}

export interface MenuResponse {
  items: MenuItem[];
  addons: Addon[];
}

export interface ConfigurePizzaRequest {
  menuItemId: number;
  size: PizzaSize;
  dough: DoughThickness;
  addonIds: number[];
}

export interface PizzaConfigurationResponse {
  menuItemId: number;
  name: string;
  size: PizzaSize;
  dough: DoughThickness;
  addons: Addon[];
  unitPrice: number;
}

export interface CartItemRequest {
  menuItemId: number;
  quantity: number;
  size?: PizzaSize;
  dough?: DoughThickness;
  addonIds?: number[];
}

export interface CartValidationRequest {
  items: CartItemRequest[];
  couponCode?: string | null;
  deliveryZoneCode?: number | null;
}

export interface CartLineResponse {
  menuItemId: number;
  name: string;
  category: MenuCategory;
  quantity: number;
  size: PizzaSize | null;
  dough: DoughThickness | null;
  addons: Addon[];
  unitPrice: number;
  lineTotal: number;
}

export interface CartSummary {
  items: CartLineResponse[];
  subtotal: number;
  couponCode: string | null;
  discount: number;
  deliveryFee: number;
  total: number;
  minimumOrderAmount: number;
  meetsMinimumOrder: boolean;
  message: string;
}

export interface DeliveryEstimateRequest {
  street: string;
  houseNumber: string;
  apartmentNumber?: string | null;
  postalCode: string;
  city: string;
}

export interface DeliveryEstimateResponse {
  zoneCode: number;
  distanceKm: number | null;
  routeMinutes: number;
  latitude: number | null;
  longitude: number | null;
  deliveryFee: number;
  minimumOrderAmount: number;
  fallbackUsed: boolean;
  message: string;
}

export interface AddressResponse {
  id: number;
  street: string;
  houseNumber: string;
  apartmentNumber: string | null;
  postalCode: string;
  city: string;
  latitude: number | null;
  longitude: number | null;
}

export interface PlaceOrderRequest {
  items: CartItemRequest[];
  couponCode?: string | null;
  deliveryAddress: DeliveryEstimateRequest;
  paymentMethod: PaymentMethod;
  customerName?: string | null;
  customerPhone?: string | null;
  customerEmail?: string | null;
  customerNotes?: string | null;
}

export interface PlaceOrderResponse {
  orderNumber: string;
  orderId: number;
  status: OrderStatus;
  estimatedDeliveryMinutes: number;
  total: number;
  deliveryZoneCode: number;
  fallbackEstimate: boolean;
  message: string;
  trackingToken?: string | null;
}

export interface OrderHistoryItem {
  orderId: number;
  orderNumber: string;
  status: OrderStatus;
  placedAt: string;
  total: number;
  estimatedDeliveryMinutes: number;
}

export interface OrderStatusResponse {
  orderId: number;
  orderNumber: string;
  status: OrderStatus;
  estimatedDeliveryMinutes: number;
  updatedAt: string;
  trackingToken?: string | null;
}

export interface OrderStatusEvent {
  orderNumber: string;
  status: OrderStatus;
  timestamp: string;
  estimatedDeliveryMinutes: number;
  waitingMinutes: number;
}

export interface TaskItemView {
  menuItemId: number;
  name: string;
  category: MenuCategory;
  quantity: number;
  size: PizzaSize | null;
  dough: DoughThickness | null;
  addonsDescription: string | null;
}

export interface KitchenTaskView {
  taskId: number;
  orderId: number;
  orderNumber: string;
  orderStatus: OrderStatus;
  taskStatus: string;
  queuePosition: number;
  pizzaCount: number;
  estimatedKitchenMinutes: number;
  placedAt: string;
  deliveryZoneCode: number;
  customerNotes: string | null;
  items: TaskItemView[];
}

export interface KitchenQueueSnapshot {
  ovenCapacity: number;
  bakeCycleMinutes: number;
  packingMinutes: number;
  dineInPizzaCount: number;
  activeOnlinePizzaCount: number;
  estimatedNextOrderWaitingMinutes: number;
  tasks: KitchenTaskView[];
}

export interface IngredientView {
  id: number;
  name: string;
  clientAddonId: number | null;
  available: boolean;
}

export interface IngredientAvailabilityResult extends IngredientView {
  clientMenuSynced: boolean;
}

export interface ReadyOrderView {
  orderId: number;
  orderNumber: string;
  deliveryZoneCode: number;
  street: string;
  houseNumber: string;
  apartmentNumber: string | null;
  postalCode: string;
  city: string;
  distanceKm: number | null;
  routeMinutes: number;
  total: number;
  placedAt: string;
}

export interface CourierView {
  id: number;
  userId: number | null;
  fullName: string;
  phone: string | null;
  available: boolean;
}

export interface DeliveryOrderSummary {
  orderId: number;
  orderNumber: string;
  status: OrderStatus;
  customerName: string;
  customerPhone: string;
  street: string;
  houseNumber: string;
  apartmentNumber: string | null;
  postalCode: string;
  city: string;
  paymentMethod: PaymentMethod;
  paymentStatus: string;
  total: number;
  customerNotes: string | null;
}

export interface DeliveryResponse {
  deliveryId: number;
  courierId: number;
  courierName: string;
  deliveryZoneCode: number;
  estimatedRouteMinutes: number;
  fallbackUsed: boolean;
  status: 'IN_PROGRESS' | 'COMPLETED';
  dispatchedAt: string;
  completedAt: string | null;
  orders: DeliveryOrderSummary[];
}
