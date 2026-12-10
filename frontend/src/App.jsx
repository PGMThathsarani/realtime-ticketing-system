import { useEffect, useState } from 'react';
import { api } from './api';
import { useLiveUpdates } from './useLiveUpdates';
import ConfigForm from './components/ConfigForm';
import StatsCards from './components/StatsCards';
import PoolMeter from './components/PoolMeter';
import ActivityLog from './components/ActivityLog';
import ParticipantChart from './components/ParticipantChart';
import RecentSales from './components/RecentSales';

export default function App() {
  const [config, setConfig] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const { status, setStatus, logs, setLogs, connected } = useLiveUpdates();

  // initial load (also works if the WebSocket is slow to connect)
  useEffect(() => {
    Promise.all([api.getConfig(), api.getStatus(), api.getLogs()])
      .then(([cfg, st, lg]) => {
        setConfig(cfg);
        setStatus(st);
        setLogs(lg);
      })
      .catch(() => setError('Cannot reach the backend. Is Spring Boot running on port 8080?'));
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
          <p className="subtitle">
            {status?.eventName ?? 'Loading...'} · Producer-Consumer simulation
          </p>
        </div>
        <div className="header-right">
          <span className={`badge state-${state.toLowerCase()}`}>{state}</span>
          <span className={`dot ${connected ? 'online' : 'offline'}`} />
          <span className="muted">{connected ? 'Live' : 'Reconnecting...'}</span>
        </div>
      </header>

      {error && (
        <div className="alert" role="alert">
          {error}
          <button className="link" onClick={() => setError('')}>dismiss</button>
        </div>
      )}

      <section className="controls">
        <button className="btn primary" disabled={busy || running} onClick={() => run(api.start)}>
          ▶ Start
        </button>
        <button className="btn danger" disabled={busy || !running} onClick={() => run(api.stop)}>
          ■ Stop
        </button>
        <button className="btn" disabled={busy} onClick={() => run(api.reset)}>
          ↺ Reset
        </button>
        {status && (
          <span className="muted elapsed">Elapsed: {(status.elapsedMs / 1000).toFixed(1)}s</span>
        )}
      </section>

      <main className="grid">
        <div className="col-main">
          <StatsCards status={status} />
          <PoolMeter status={status} />
          <div className="two-col">
            <ParticipantChart title="Tickets bought per customer" data={status?.purchasesByCustomer} label="Customer" />
            <ParticipantChart title="Tickets released per vendor" data={status?.releasesByVendor} label="Vendor" />
          </div>
          <RecentSales trigger={status?.sold} />
        </div>
        <aside className="col-side">
          {config && <ConfigForm config={config} disabled={running || busy} onSave={saveConfig} />}
          <ActivityLog logs={logs} />
        </aside>
      </main>

      <footer className="footer muted">
        Spring Boot · React · REST · WebSocket (STOMP) · multi-threaded Producer-Consumer
      </footer>
    </div>
  );
}
