// Модель: доступ к REST API через API Gateway. Все запросы несут JWT, ошибки разбираются из Problem Details (RFC 9457).
import { session } from './session.js';

export class ApiError extends Error {
  constructor(status, problem) {
    super(problem?.detail || problem?.title || `Ошибка ${status}`);
    this.status = status;
    this.code = problem?.code;
    this.problem = problem;
  }
}

async function request(method, path, body, { raw = false } = {}) {
  const headers = {};
  const token = session.token();
  if (token) headers.Authorization = `Bearer ${token}`;
  let payload;
  if (body instanceof FormData) {
    payload = body;
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  const res = await fetch(path, { method, headers, body: payload });
  if (res.status === 401 && token) {
    session.clear();
    location.hash = '#/login';
  }
  if (!res.ok) {
    let problem = null;
    try { problem = await res.json(); } catch { /* тело не JSON */ }
    if (res.status === 429) problem = { ...(problem || {}), detail: 'Слишком много запросов, повторите через несколько секунд' };
    throw new ApiError(res.status, problem);
  }
  if (raw) return res;
  if (res.status === 204) return null;
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

const qs = (params) => {
  const p = Object.entries(params || {}).filter(([, v]) => v !== undefined && v !== null && v !== '');
  return p.length ? '?' + new URLSearchParams(p).toString() : '';
};

export const api = {
  // Identity Service
  login: (email, password) => request('POST', '/api/auth/login', { email, password }),
  register: (data) => request('POST', '/api/auth/register', data),
  logout: () => request('POST', '/api/auth/logout'),
  me: () => request('GET', '/api/users/me'),
  users: () => request('GET', '/api/users'),
  setUserActive: (id, active) => request('PATCH', `/api/users/${id}`, { active }),
  vehicles: () => request('GET', '/api/vehicles'),
  addVehicle: (data) => request('POST', '/api/vehicles', data),
  // Order Service
  orders: (params) => request('GET', '/api/orders' + qs(params)),
  createOrder: (data) => request('POST', '/api/orders', data),
  publishOrder: (id) => request('POST', `/api/orders/${id}/publish`),
  cancelOrder: (id, reason) => request('POST', `/api/orders/${id}/cancel`, { reason }),
  offers: (orderId) => request('GET', `/api/orders/${orderId}/offers`),
  createOffer: (orderId, data) => request('POST', `/api/orders/${orderId}/offers`, data),
  acceptOffer: (offerId) => request('POST', `/api/offers/${offerId}/accept`),
  myOffers: () => request('GET', '/api/offers/my'),
  market: (params) => request('GET', '/api/market/orders' + qs(params)),
  // API Gateway — агрегированная карточка заявки (API Composition)
  orderCard: (id) => request('GET', `/api/composite/orders/${id}`),
  // Trip Service
  trips: (params) => request('GET', '/api/trips' + qs(params)),
  trip: (id) => request('GET', `/api/trips/${id}`),
  tripStats: () => request('GET', '/api/trips/stats'),
  changeTripStatus: (id, status, comment) => request('POST', `/api/trips/${id}/status`, { status, comment }),
  checkpoints: (id) => request('GET', `/api/trips/${id}/checkpoints`),
  addCheckpoint: (id, data) => request('POST', `/api/trips/${id}/checkpoints`, data),
  // Document Service
  documents: (tripId) => request('GET', `/api/trips/${tripId}/documents`),
  uploadDocument: (tripId, type, file) => {
    const form = new FormData();
    form.append('file', file);
    return request('POST', `/api/trips/${tripId}/documents${qs({ type })}`, form);
  },
  signDocument: (id) => request('POST', `/api/documents/${id}/sign`),
  documentFile: (id) => request('GET', `/api/documents/${id}/file`, undefined, { raw: true }),
  // Notification Service
  notifications: () => request('GET', '/api/notifications?size=15'),
  unreadCount: () => request('GET', '/api/notifications/unread-count'),
  readNotification: (id) => request('POST', `/api/notifications/${id}/read`),
  readAllNotifications: () => request('POST', '/api/notifications/read-all'),
};
