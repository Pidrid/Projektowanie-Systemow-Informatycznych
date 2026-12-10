import { DoughThickness, OrderStatus, PizzaSize } from '../models/api.models';

export const ORDER_STATUS_LABELS: Record<OrderStatus, string> = {
  NEW: 'Nowe',
  ACCEPTED: 'Przyjęte',
  PREPARING: 'W przygotowaniu',
  BAKING: 'W piecu',
  READY: 'Gotowe do wysyłki',
  IN_DELIVERY: 'W drodze',
  DELIVERED: 'Dostarczone',
  CANCELLED: 'Anulowane',
};

export const ORDER_STATUS_BADGE_CLASSES: Record<OrderStatus, string> = {
  NEW: 'bg-sky-100 text-sky-800',
  ACCEPTED: 'bg-indigo-100 text-indigo-800',
  PREPARING: 'bg-amber-100 text-amber-900',
  BAKING: 'bg-orange-100 text-orange-900',
  READY: 'bg-emerald-100 text-emerald-800',
  IN_DELIVERY: 'bg-purple-100 text-purple-800',
  DELIVERED: 'bg-green-100 text-green-800',
  CANCELLED: 'bg-rose-100 text-rose-800',
};

export const PIZZA_SIZE_LABELS: Record<PizzaSize, string> = {
  SMALL: 'Mała (26 cm)',
  MEDIUM: 'Średnia (32 cm)',
  LARGE: 'Duża (42 cm)',
};

export const DOUGH_LABELS: Record<DoughThickness, string> = {
  THIN: 'Cienkie',
  CLASSIC: 'Klasyczne',
  THICK: 'Grube',
};
