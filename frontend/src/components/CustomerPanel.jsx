import { useCallback, useEffect, useState } from 'react';
import { api } from '../api';

/** Customer (consumer) view: buy tickets from the shared pool. */
export default function CustomerPanel({ status }) {
  const [tickets, setTickets] = useState([]);
  const [message, setMessage] = useState(null);
  const [busy, setBusy] = useState(false);

  const running = status?.state === 'RUNNING';
  const poolEmpty = status && status.available === 0;

  const refresh = useCallback(() => {
    api.getMyTickets().then(setTickets).catch(() => {});
  }, []);

  useEffect(() => { refresh(); }, [refresh]);

  const buy = async () => {
    setBusy(true);
    try {
      const ticket = await api.buyTicket();
      setMessage({ ok: true, text: `🎉 You bought ticket #${ticket.id}!` });
      refresh();
    } catch (e) {
      setMessage({ ok: false, text: e.message });
    } finally {
      setBusy(false);
    }
  };

  const total = tickets.reduce((sum, t) => sum + Number(t.price), 0);

  return (
    <section className="card role-panel">
      <div className="role-panel-head">
        <div>
          <h2>Customer panel</h2>
          <p className="muted small">You are a consumer. You compete with other customers for tickets in the pool.</p>
        </div>
        <button className="btn primary big" onClick={buy} disabled={busy || !running}>
          🛒 Buy ticket
        </button>
      </div>
      {running && poolEmpty && <p className="muted small">The pool is empty right now. Vendors are adding tickets, so try again in a moment.</p>}
      {message && <p className={message.ok ? 'ok-text' : 'error-text'}>{message.text}</p>}

      <h3 className="sub-heading">My tickets ({tickets.length})</h3>
      {tickets.length === 0 ? (
        <p className="muted small">You have not bought any tickets yet.</p>
      ) : (
        <>
          <ul className="ticket-cards">
            {tickets.map((t) => (
              <li key={t.id} className="ticket-card">
                <span className="ticket-no">#{t.id}</span>
                <span>{t.eventName}</span>
                <span className="muted small">LKR {Number(t.price).toLocaleString()} · from {t.vendorName}</span>
              </li>
            ))}
          </ul>
          <p className="muted small">Total spent: LKR {total.toLocaleString()}</p>
        </>
      )}
    </section>
  );
}
