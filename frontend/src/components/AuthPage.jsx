import { useState } from 'react';
import { api, getApiUrl, setApiUrl } from '../api';

const ROLES = [
  { value: 'CUSTOMER', label: 'Customer', hint: 'Buy tickets' },
  { value: 'VENDOR', label: 'Vendor', hint: 'Release tickets' },
];

/** Login and register in one page, with a switch between them. */
export default function AuthPage({ onLoggedIn, notice }) {
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ username: '', password: '', confirm: '', fullName: '', role: 'CUSTOMER' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const isRegister = mode === 'register';

  const update = (name) => (e) => {
    setError('');
    setForm((f) => ({ ...f, [name]: e.target.value }));
  };

  const switchMode = (next) => {
    setMode(next);
    setError('');
  };

  const submit = async (e) => {
    e.preventDefault();
    if (isRegister) {
      if (form.password.length < 6) return setError('Password must be at least 6 characters');
      if (form.password !== form.confirm) return setError('Passwords do not match');
    }
    setBusy(true);
    try {
      const result = isRegister
        ? await api.register({
            username: form.username.trim(),
            password: form.password,
            fullName: form.fullName.trim(),
            role: form.role,
          })
        : await api.login(form.username.trim(), form.password);
      onLoggedIn(result);
    } catch (err) {
      setError(err.message === 'Failed to fetch'
        ? 'Cannot reach the backend. Is Spring Boot running on port 8080?'
        : err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-wrap">
      <div className="auth-card card">
        <h1 className="auth-title">🎟️ Event Ticketing</h1>
        <p className="muted auth-sub">{isRegister ? 'Create your account' : 'Log in to continue'}</p>

        <div className="tabs" role="tablist">
          <button type="button" role="tab" aria-selected={!isRegister}
            className={`tab ${!isRegister ? 'active' : ''}`} onClick={() => switchMode('login')}>
            Log in
          </button>
          <button type="button" role="tab" aria-selected={isRegister}
            className={`tab ${isRegister ? 'active' : ''}`} onClick={() => switchMode('register')}>
            Register
          </button>
        </div>

        {notice && !error && <p className="notice">{notice}</p>}

        <form onSubmit={submit}>
          {isRegister && (
            <label className="field">
              <span>Full name</span>
              <input value={form.fullName} onChange={update('fullName')} required maxLength={80}
                placeholder="e.g. Maneesha Perera" autoComplete="name" />
            </label>
          )}

          <label className="field">
            <span>Username</span>
            <input value={form.username} onChange={update('username')} required minLength={3} maxLength={30}
              pattern="[A-Za-z0-9_.]+" title="Letters, numbers, _ and . only"
              placeholder="e.g. maneesha" autoComplete="username" />
          </label>

          <label className="field">
            <span>Password</span>
            <input type="password" value={form.password} onChange={update('password')} required
              minLength={isRegister ? 6 : undefined}
              autoComplete={isRegister ? 'new-password' : 'current-password'} />
          </label>

          {isRegister && (
            <>
              <label className="field">
                <span>Confirm password</span>
                <input type="password" value={form.confirm} onChange={update('confirm')} required
                  autoComplete="new-password" />
              </label>

              <fieldset className="role-picker">
                <legend>I am a</legend>
                {ROLES.map((r) => (
                  <label key={r.value} className={`role-option ${form.role === r.value ? 'selected' : ''}`}>
                    <input type="radio" name="role" value={r.value} checked={form.role === r.value}
                      onChange={update('role')} />
                    <strong>{r.label}</strong>
                    <span className="muted small">{r.hint}</span>
                  </label>
                ))}
              </fieldset>
            </>
          )}

          {error && <p className="error-text" role="alert">{error}</p>}

          <button type="submit" className="btn primary full" disabled={busy}>
            {busy ? 'Please wait...' : isRegister ? 'Create account' : 'Log in'}
          </button>
        </form>

        {!isRegister && (
          <p className="muted small auth-hint">
            Admin? Use the admin account created when the backend first started.
          </p>
        )}

        <ServerSettings />
      </div>
    </div>
  );
}

/** Lets you point the website at a different backend, e.g. a new Cloudflare Tunnel link. */
function ServerSettings() {
  const [url, setUrl] = useState(getApiUrl());
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState('');

  const save = (e) => {
    e.preventDefault();
    const value = url.trim();
    if (value && !/^https?:\/\/.+/.test(value)) {
      setError('The address must start with http:// or https://');
      return;
    }
    setError('');
    setApiUrl(value);
    setUrl(getApiUrl());
    setSaved(true);
  };

  return (
    <details className="server-settings">
      <summary className="muted small">Server settings</summary>
      <form onSubmit={save}>
        <label className="field">
          <span>Backend address</span>
          <input value={url} onChange={(e) => { setUrl(e.target.value); setSaved(false); setError(''); }}
            placeholder="https://xxxx.trycloudflare.com" />
        </label>
        {error && <p className="error-text">{error}</p>}
        <button type="submit" className="btn full">{saved ? '✓ Saved' : 'Save address'}</button>
        <p className="muted small">Leave empty and save to use the default address.</p>
      </form>
    </details>
  );
}
