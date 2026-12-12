// REST client for the Spring Boot backend.
import { getToken } from './auth';

const API_KEY = 'ticketing.apiUrl';
const DEFAULT_API = import.meta.env.VITE_API_URL || 'http://localhost:8080';

function clean(url) {
  return url.trim().replace(/\/+$/, '');
}

// A backend address can be given in the link: https://your-site.vercel.app/?api=https://xyz.trycloudflare.com
try {
  const fromLink = new URLSearchParams(window.location.search).get('api');
  if (fromLink) {
    localStorage.setItem(API_KEY, clean(fromLink));
    window.history.replaceState(null, '', window.location.pathname);
  }
} catch {
  // ignore
}

/** The backend address in use: one saved on the login page, or the default. */
export function getApiUrl() {
  try {
    return localStorage.getItem(API_KEY) || DEFAULT_API;
  } catch {
    return DEFAULT_API;
  }
}

/** Saves a new backend address (for example a new Cloudflare Tunnel link). Empty = use the default. */
export function setApiUrl(url) {
  try {
    if (url && url.trim()) localStorage.setItem(API_KEY, clean(url));
    else localStorage.removeItem(API_KEY);
  } catch {
    // ignore
  }
}

export function getWsUrl() {
  return getApiUrl().replace(/^http/, 'ws') + '/ws';
}

async function request(path, options = {}) {
  const token = getToken();
  const res = await fetch(`${getApiUrl()}${path}`, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
  });
  const body = await res.json().catch(() => null);
  if (res.status === 401 && token) {
    // token expired or backend restarted -> tell the app to show the login page
    window.dispatchEvent(new Event('auth:expired'));
  }
  if (!res.ok) {
    const details = body?.details ? `: ${body.details.join(', ')}` : '';
    throw new Error((body?.error || `Request failed (${res.status})`) + details);
  }
  return body;
}

const post = (path, data) =>
  request(path, { method: 'POST', body: data ? JSON.stringify(data) : undefined });

export const api = {
  // auth
  login: (username, password) => post('/api/auth/login', { username, password }),
  register: (form) => post('/api/auth/register', form),
  logout: () => post('/api/auth/logout'),

  // everyone (logged in)
  getConfig: () => request('/api/config'),
  getStatus: () => request('/api/simulation/status'),
  getLogs: () => request('/api/simulation/logs'),
  getRecentSales: () => request('/api/tickets/recent'),

  // admin
  saveConfig: (config) => request('/api/config', { method: 'PUT', body: JSON.stringify(config) }),
  start: () => post('/api/simulation/start'),
  stop: () => post('/api/simulation/stop'),
  reset: () => post('/api/simulation/reset'),
  getUsers: () => request('/api/admin/users'),

  // vendor
  releaseTicket: () => post('/api/vendor/release'),
  getVendorTickets: () => request('/api/vendor/my-tickets'),

  // customer
  buyTicket: () => post('/api/customer/purchase'),
  getMyTickets: () => request('/api/customer/my-tickets'),
};
