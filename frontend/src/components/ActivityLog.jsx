const ICONS = { RELEASED: '📤', PURCHASED: '🛒', SYSTEM: '⚙️' };

export default function ActivityLog({ logs }) {
  return (
    <section className="card log">
      <h2>Live activity</h2>
      {logs.length === 0 ? (
        <p className="muted small">Waiting for events...</p>
      ) : (
        <ul>
          {logs.map((l, i) => (
            <li key={`${l.timestamp}-${i}`} className={`log-${l.type.toLowerCase()}`}>
              <span className="log-time">{new Date(l.timestamp).toLocaleTimeString()}</span>
              <span>{ICONS[l.type] ?? '•'} {l.message}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
