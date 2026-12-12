import { useCallback, useEffect, useState } from 'react';
import { api } from '../api';

/** Vendor (producer) view: release tickets into the shared pool. */
export default function VendorPanel({ status, username }) {
  const [mine, setMine] = useState({ released: 0, soldCount: 0, sold: [] });
  const [message, setMessage] = useState(null);
  const [busy, setBusy] = useState(false);

  const running = status?.state === 'RUNNING';
  const poolFull = status && status.available >= status.maxTicketCapacity;
  const allReleased = status && status.remainingToRelease <= 0;

  const refresh = useCallback(() => {
    api.getVendorTickets().then(setMine).catch(() => {});
  }, []);

  useEffect(() => { refresh(); }, [refresh, status?.sold]);

  const release = async () => {
    setBusy(true);
    try {
      const ticket = await api.releaseTicket();
      setMessage({ ok: true, text: `Ticket #${ticket.id} released into the pool.` });
      refresh();
    } catch (e) {
      setMessage({ ok: false, text: e.message });
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="card role-panel">
      <div className="role-panel-head">
        <div>
          <h2>Vendor panel</h2>
          <p className="muted small">You are a producer. Each click adds one ticket to the shared pool.</p>
        </div>
        <button className="btn primary big" onClick={release} disabled={busy || !running || poolFull || allReleased}>
          📤 Release ticket
        </button>
      </div>
      {running && poolFull && <p className="muted small">The pool is full. Wait until customers buy some tickets.</p>}
      {running && allReleased && <p className="muted small">All tickets for this event have been released.</p>}
      {message && <p className={message.ok ? 'ok-text' : 'error-text'}>{message.text}</p>}

      <div className="mini-stats">
        <div><strong>{mine.released}</strong><span className="muted small">released by you</span></div>
        <div><strong>{mine.soldCount}</strong><span className="muted small">of yours sold</span></div>
      </div>

      {mine.sold.length > 0 && (
        <details>
          <summary className="muted small">Who bought your tickets ({mine.sold.length})</summary>
          <ul className="ticket-list">
            {mine.sold.slice(0, 30).map((t) => (
              <li key={t.id}>#{t.id} → {t.customerName}{t.customerName === username ? ' (you)' : ''}</li>
            ))}
          </ul>
        </details>
      )}
    </section>
  );
}
