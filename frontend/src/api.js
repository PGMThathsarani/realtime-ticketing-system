// REST client for the Spring Boot backend.

export const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';
export const WS_URL = API_URL.replace(/^http/, 'ws') + '/ws';

async function request(path, options = {}) {
  const res = await fetch(`${API_URL}${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  const body = await res.json().catch(() => null);
  if (!res.ok) {
    const details = body?.details ? `: ${body.details.join(', ')}` : '';
    throw new Error((body?.error || `Request failed (${res.status})`) + details);
  }
  return body;
}

export const api = {
  getConfig: () => request('/api/config'),
  saveConfig: (config) => request('/api/config', { method: 'PUT', body: JSON.stringify(config) }),
  start: () => request('/api/simulation/start', { method: 'POST' }),
  stop: () => request('/api/simulation/stop', { method: 'POST' }),
  reset: () => request('/api/simulation/reset', { method: 'POST' }),
  getStatus: () => request('/api/simulation/status'),
  getLogs: () => request('/api/simulation/logs'),
  getRecentSales: () => request('/api/tickets/recent'),
};
