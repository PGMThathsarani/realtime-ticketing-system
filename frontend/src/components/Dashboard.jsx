import { useEffect, useState } from 'react';
import { api } from '../api';
import { useLiveUpdates } from '../useLiveUpdates';
import ConfigForm from './ConfigForm';
import StatsCards from './StatsCards';
import PoolMeter from './PoolMeter';
import ActivityLog from './ActivityLog';
import ParticipantChart from './ParticipantChart';
import RecentSales from './RecentSales';
import UsersPanel from './UsersPanel';
import VendorPanel from './VendorPanel';
import CustomerPanel from './CustomerPanel';

const ROLE_LABEL = { ADMIN: 'Admin', VENDOR: 'Vendor', CUSTOMER: 'Customer' };

/** The main page after login. What you see depends on your role. */
export default function Dashboard({ user, onLogout }) {
  const [config, setConfig] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const { status, setStatus, logs, setLogs, connected } = useLiveUpdates();

  const isAdmin = user.role === 'ADMIN';

  useEffect(() => {
    Promise.all([api.getConfig(), api.getStatus(), api.getLogs()])
      .then(([cfg, st, lg]) => {
        setConfig(cfg);
        setStatus(st);
        setLogs(lg);
      })
      .catch((e) => setError(e.message === 'Failed to fetch'
        ? 'Cannot reach the backend. Is Spring Boot running on port 8080?'
        : e.message));
  }, [setStatus, setLogs]);

  // fallback polling while the WebSocket is disconnected
  useEffect(() => {
    if (connected) return undefined;
    const id = setInterval(() => api.getStatus().then(setStatus).catch(() => {}), 2000);
    return () => clearInterval(id);
  }, [connected, setStatus]);

  const run = async (action) => {
    setBusy(true);
    setError('');
    try {
      const result = await action();
      if (result?.state) setStatus(result);
      return result;
    } catch (e) {
      setError(e.message);
      return null;
    } finally {
      setBusy(false);
    }
  };

  const saveConfig = async (newConfig) => {
    const saved = await run(() => api.saveConfig(newConfig));
    if (saved) setConfig(saved);
    return Boolean(saved);
  };

  const state = status?.state ?? 'IDLE';
  const running = state === 'RUNNING';

  return (
    <div className="app">
      <header className="header">
        <div>
          <h1>🎟️ Real-Time Event Ticketing</h1>
          <p className="subtitle">{status?.eventName ?? 'Loading...'}</p>
        </div>
        <div className="header-right">
          <span className={`badge state-${state.toLowerCase()}`}>{state}</span>
          <span className={`dot ${connected ? 'online' : 'offline'}`} title={connected ? 'Live' : 'Reconnecting'} />
          <span className="user-chip">
            <span className={`role-tag role-${user.role.toLowerCase()}`}>{ROLE_LABEL[user.role]}</span>
            {user.fullName}
          </span>
          <button className="btn small-btn" onClick={onLogout}>Log out</button>
        </div>
      </header>

      {error && (
        <div className="alert" role="alert">
          {error}
          <button className="link" onClick={() => setError('')}>dismiss</button>
        </div>
      )}

      {isAdmin && (
        <section className="controls">
          <button className="btn primary" disabled={busy || running} onClick={() => run(api.start)}>▶ Start sale</button>
          <button className="btn danger" disabled={busy || !running} onClick={() => run(api.stop)}>■ Stop</button>
          <button className="btn" disabled={busy} onClick={() => run(api.reset)}>↺ Reset</button>
          {status && <span className="muted elapsed">Elapsed: {(status.elapsedMs / 1000).toFixed(1)}s</span>}
        </section>
      )}
      {!isAdmin && !running && (
        <div className="notice wide">
          {state === 'COMPLETED' ? 'This sale has finished. All tickets are sold.' : 'Ticket sales are closed right now. The admin will open them soon.'}
        </div>
      )}

      <main className="grid">
        <div className="col-main">
          {user.role === 'VENDOR' && <VendorPanel status={status} username={user.username} />}
          {user.role === 'CUSTOMER' && <CustomerPanel status={status} username={user.username} />}
          <StatsCards status={status} />
          <PoolMeter status={status} />
          <div className="two-col">
            <ParticipantChart title="Tickets bought per customer" data={status?.purchasesByCustomer} me={user.username} />
            <ParticipantChart title="Tickets released per vendor" data={status?.releasesByVendor} me={user.username} />
          </div>
          <RecentSales trigger={status?.sold} />
        </div>
        <aside className="col-side">
          {isAdmin && config && <ConfigForm config={config} disabled={running || busy} onSave={saveConfig} />}
          {isAdmin && <UsersPanel />}
          <ActivityLog logs={logs} />
        </aside>
      </main>

      <footer className="footer muted">
        Spring Boot · React · REST · WebSocket (STOMP) · multi-threaded Producer-Consumer
      </footer>
    </div>
  );
}
