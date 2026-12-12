// Keeps the login (token + user) in the browser so a page refresh doesn't log you out.

const KEY = 'ticketing.auth';

export function loadAuth() {
  try {
    const raw = localStorage.getItem(KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function saveAuth(auth) {
  try {
    localStorage.setItem(KEY, JSON.stringify(auth));
  } catch {
    // storage not available (private mode) - login still works until refresh
  }
}

export function clearAuth() {
  try {
    localStorage.removeItem(KEY);
  } catch {
    // ignore
  }
}

export function getToken() {
  return loadAuth()?.token ?? null;
}
