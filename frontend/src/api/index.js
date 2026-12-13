import client from './client';

const d = (p) => p.then((r) => r.data);
const clean = (params) => Object.fromEntries(Object.entries(params || {}).filter(([, v]) => v !== '' && v !== null && v !== undefined));

/** Every function maps to a real backend endpoint (see docs/API.md). */
export const authApi = {
  register: (body) => d(client.post('/api/auth/register', body)),
  login: (body) => d(client.post('/api/auth/login', body)),
  logout: () => d(client.post('/api/auth/logout')),
};

export const userApi = {
  me: () => d(client.get('/api/users/me')),
  update: (body) => d(client.put('/api/users/me', body)),
  changePassword: (body) => d(client.put('/api/users/me/password', body)),
  uploadAvatar: (file) => {
    const fd = new FormData();
    fd.append('file', file);
    return d(client.post('/api/users/me/avatar', fd, { headers: { 'Content-Type': 'multipart/form-data' } }));
  },
  removeAvatar: () => d(client.delete('/api/users/me/avatar')),
  history: () => d(client.get('/api/users/me/history')),
};

export const stateApi = {
  list: (type) => d(client.get('/api/states', { params: clean({ type }) })),
  get: (slug) => d(client.get(`/api/states/${slug}`)),
  districts: (slug) => d(client.get(`/api/states/${slug}/districts`)),
};

export const destinationApi = {
  search: (params) => d(client.get('/api/destinations', { params: clean(params) })),
  featured: () => d(client.get('/api/destinations/featured')),
  collections: () => d(client.get('/api/destinations/collections')),
  categories: () => d(client.get('/api/destinations/categories')),
  recommendations: (params) => d(client.get('/api/destinations/recommendations', {
    params: clean(params),
    paramsSerializer: { indexes: null },
  })),
  get: (idOrSlug) => d(client.get(`/api/destinations/${idOrSlug}`)),
  attractions: (id) => d(client.get(`/api/destinations/${id}/attractions`)),
  nearby: (id, radiusKm = 150) => d(client.get(`/api/destinations/${id}/nearby`, { params: { radiusKm } })),
  hotels: (id) => d(client.get(`/api/destinations/${id}/hotels`)),
  /** Every destination (the search endpoint is paged at 60), sorted by name - for pickers. */
  all: async () => {
    const first = await d(client.get('/api/destinations', { params: { size: 60, page: 0, sort: 'name' } }));
    const rest = await Promise.all(Array.from({ length: Math.max(0, first.totalPages - 1) },
      (_, i) => d(client.get('/api/destinations', { params: { size: 60, page: i + 1, sort: 'name' } }))));
    return [first, ...rest].flatMap((r) => r.content);
  },
};

export const activityApi = {
  search: (params) => d(client.get('/api/activities', { params: clean(params) })),
  get: (id) => d(client.get(`/api/activities/${id}`)),
  recommendations: (params) => d(client.get('/api/activities/recommendations', {
    params: clean(params),
    paramsSerializer: { indexes: null },
  })),
};

export const hotelApi = {
  search: (params) => d(client.get('/api/hotels', { params: clean(params) })),
  get: (id) => d(client.get(`/api/hotels/${id}`)),
  create: (body) => d(client.post('/api/hotels', body)),
  update: (id, body) => d(client.put(`/api/hotels/${id}`, body)),
  remove: (id) => d(client.delete(`/api/hotels/${id}`)),
};

export const transportApi = {
  providers: (type) => d(client.get('/api/transport/providers', { params: clean({ type }) })),
  plan: (params) => d(client.get('/api/transport/plan', { params: clean(params) })),
};

export const tripApi = {
  list: (params) => d(client.get('/api/trips', { params: clean(params) })),
  get: (id) => d(client.get(`/api/trips/${id}`)),
  create: (body) => d(client.post('/api/trips', body)),
  update: (id, body) => d(client.put(`/api/trips/${id}`, body)),
  setStatus: (id, status) => d(client.patch(`/api/trips/${id}/status`, { status })),
  archive: (id, archived = true) => d(client.patch(`/api/trips/${id}/archive`, null, { params: { archived } })),
  duplicate: (id) => d(client.post(`/api/trips/${id}/duplicate`)),
  remove: (id) => d(client.delete(`/api/trips/${id}`)),
  bookings: (id) => d(client.get(`/api/trips/${id}/bookings`)),
  map: (id) => d(client.get(`/api/trips/${id}/map`)),
  route: (id, day) => d(client.get(`/api/trips/${id}/map/route`, { params: clean({ day }) })),
};

export const itineraryApi = {
  get: (tripId) => d(client.get(`/api/trips/${tripId}/itinerary`)),
  add: (tripId, body) => d(client.post(`/api/trips/${tripId}/itinerary`, body)),
  reorder: (tripId, items) => d(client.put(`/api/trips/${tripId}/itinerary/reorder`, { items })),
  update: (id, body) => d(client.put(`/api/itinerary/${id}`, body)),
  complete: (id, completed) => d(client.patch(`/api/itinerary/${id}/complete`, { completed })),
  remove: (id) => d(client.delete(`/api/itinerary/${id}`)),
};

/** Booking records: details of bookings made with providers outside TravelMate (no payments here). */
export const bookingApi = {
  mine: (params) => d(client.get('/api/bookings', { params: clean(params) })),
  forTrip: (tripId) => d(client.get(`/api/trips/${tripId}/bookings`)),
  get: (id) => d(client.get(`/api/bookings/${id}`)),
  create: (body) => d(client.post('/api/bookings', body)),
  update: (id, body) => d(client.put(`/api/bookings/${id}`, body)),
  setStatus: (id, status) => d(client.patch(`/api/bookings/${id}/status`, { status })),
  addToItinerary: (id) => d(client.post(`/api/bookings/${id}/itinerary`)),
  recordExpense: (id, body) => d(client.post(`/api/bookings/${id}/expense`, body || {})),
  remove: (id) => d(client.delete(`/api/bookings/${id}`)),
};

export const expenseApi = {
  list: (tripId) => d(client.get(`/api/trips/${tripId}/expenses`)),
  create: (tripId, body) => d(client.post(`/api/trips/${tripId}/expenses`, body)),
  update: (id, body) => d(client.put(`/api/expenses/${id}`, body)),
  remove: (id) => d(client.delete(`/api/expenses/${id}`)),
  budget: (tripId) => d(client.get(`/api/trips/${tripId}/budget-summary`)),
  allocations: (tripId, body) => d(client.put(`/api/trips/${tripId}/budget-allocations`, body)),
  balances: (tripId) => d(client.get(`/api/trips/${tripId}/balances`)),
  settlements: (tripId) => d(client.get(`/api/trips/${tripId}/settlements`)),
  settle: (tripId, body) => d(client.post(`/api/trips/${tripId}/settlements`, body)),
  removeSettlement: (tripId, id) => d(client.delete(`/api/trips/${tripId}/settlements/${id}`)),
};

export const groupApi = {
  members: (tripId) => d(client.get(`/api/trips/${tripId}/members`)),
  updateRole: (tripId, memberId, role) => d(client.patch(`/api/trips/${tripId}/members/${memberId}`, { role })),
  removeMember: (tripId, memberId) => d(client.delete(`/api/trips/${tripId}/members/${memberId}`)),
  invitations: (tripId) => d(client.get(`/api/trips/${tripId}/invitations`)),
  invite: (tripId, body) => d(client.post(`/api/trips/${tripId}/invitations`, body)),
  cancelInvitation: (tripId, id) => d(client.delete(`/api/trips/${tripId}/invitations/${id}`)),
  myInvitations: () => d(client.get('/api/invitations')),
  accept: (id) => d(client.post(`/api/invitations/${id}/accept`)),
  reject: (id) => d(client.post(`/api/invitations/${id}/reject`)),
  comments: (tripId) => d(client.get(`/api/trips/${tripId}/comments`)),
  comment: (tripId, body) => d(client.post(`/api/trips/${tripId}/comments`, body)),
  removeComment: (tripId, id) => d(client.delete(`/api/trips/${tripId}/comments/${id}`)),
};

export const assistantApi = {
  chat: (body) => d(client.post('/api/assistant/chat', body)),
  conversations: () => d(client.get('/api/assistant/conversations')),
  conversation: (id) => d(client.get(`/api/assistant/conversations/${id}`)),
  remove: (id) => d(client.delete(`/api/assistant/conversations/${id}`)),
  suggestions: (tripId) => d(client.get('/api/assistant/suggestions', { params: clean({ tripId }) })),
};

export const notificationApi = {
  list: (params) => d(client.get('/api/notifications', { params: clean(params) })),
  unreadCount: () => d(client.get('/api/notifications/unread-count')),
  markRead: (id, read = true) => d(client.patch(`/api/notifications/${id}/read`, null, { params: { read } })),
  readAll: () => d(client.post('/api/notifications/read-all')),
  remove: (id) => d(client.delete(`/api/notifications/${id}`)),
};

export const reviewApi = {
  list: (targetType, targetId) => d(client.get('/api/reviews', { params: { targetType, targetId } })),
  mine: () => d(client.get('/api/reviews/mine')),
  create: (body) => d(client.post('/api/reviews', body)),
  update: (id, body) => d(client.put(`/api/reviews/${id}`, body)),
  remove: (id) => d(client.delete(`/api/reviews/${id}`)),
};

export const favouriteApi = {
  list: () => d(client.get('/api/favourites')),
  add: (targetType, targetId) => d(client.post('/api/favourites', { targetType, targetId })),
  remove: (targetType, targetId) => d(client.delete(`/api/favourites/${targetType}/${targetId}`)),
};

export const miscApi = {
  dashboard: () => d(client.get('/api/dashboard')),
  currencies: () => d(client.get('/api/currencies')),
  rates: (base) => d(client.get('/api/currencies/rates', { params: { base } })),
  convert: (amount, from, to) => d(client.get('/api/currencies/convert', { params: { amount, from, to } })),
  distance: (p) => d(client.get('/api/maps/distance', { params: p })),
  points: (params) => d(client.get('/api/maps/points', { params: clean(params) })),
  publicConfig: () => d(client.get('/api/config/public')),
};

export const adminApi = {
  dashboard: () => d(client.get('/api/admin/dashboard')),
  analytics: () => d(client.get('/api/admin/analytics')),
  users: (params) => d(client.get('/api/admin/users', { params: clean(params) })),
  setRoles: (id, roles) => d(client.patch(`/api/admin/users/${id}/roles`, { roles })),
  setStatus: (id, enabled) => d(client.patch(`/api/admin/users/${id}/status`, { enabled })),
  rates: () => d(client.get('/api/admin/rates')),
  setRate: (currency, perUsd) => d(client.put('/api/admin/rates', { currency, perUsd })),
  importFile: (entity, file, dryRun) => {
    const fd = new FormData();
    fd.append('file', file);
    return d(client.post(`/api/admin/import/${entity}`, fd, {
      params: { dryRun: !!dryRun }, headers: { 'Content-Type': 'multipart/form-data' },
    }));
  },
  reviews: (params) => d(client.get('/api/admin/reviews', { params: clean(params) })),
  moderateReview: (id, status) => d(client.patch(`/api/admin/reviews/${id}`, { status })),
  deleteReview: (id) => d(client.delete(`/api/admin/reviews/${id}`)),
  create: (resource, body) => d(client.post(`/api/admin/${resource}`, body)),
  update: (resource, id, body) => d(client.put(`/api/admin/${resource}/${id}`, body)),
  remove: (resource, id) => d(client.delete(`/api/admin/${resource}/${id}`)),
};
