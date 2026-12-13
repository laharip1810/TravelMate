import axios from 'axios';

const TOKEN_KEY = 'travelmate.token';

export const tokenStore = {
  get() {
    try { return localStorage.getItem(TOKEN_KEY); } catch { return null; }
  },
  set(token) {
    try { token ? localStorage.setItem(TOKEN_KEY, token) : localStorage.removeItem(TOKEN_KEY); } catch { /* storage unavailable */ }
  },
};

/** Axios instance: attaches the JWT and normalises errors into { status, code, message, fieldErrors }. */
const client = axios.create({
  baseURL: (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, ''),
  timeout: 45000,
  headers: { 'Content-Type': 'application/json' },
});

client.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

let onUnauthorized = null;
export function setUnauthorizedHandler(fn) { onUnauthorized = fn; }

client.interceptors.response.use(
  (res) => res,
  (error) => {
    const res = error.response;
    const normalized = {
      status: res?.status ?? 0,
      code: res?.data?.code ?? (res ? 'HTTP_' + res.status : 'NETWORK_ERROR'),
      message: res?.data?.message
        || (res ? `Request failed (${res.status})` : 'Cannot reach the TravelMate server. Is the backend running?'),
      fieldErrors: res?.data?.fieldErrors ?? null,
    };
    if (normalized.status === 401 && tokenStore.get() && onUnauthorized) onUnauthorized();
    return Promise.reject(normalized);
  },
);

/** Absolute URL for backend-served files such as uploaded avatars. */
export function assetUrl(path) {
  if (!path) return null;
  if (/^https?:\/\//.test(path)) return path;
  return `${(import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')}${path}`;
}

export default client;
