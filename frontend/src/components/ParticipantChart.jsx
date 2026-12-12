export default function ParticipantChart({ title, data, me }) {
  const entries = Object.entries(data ?? {});
  const max = Math.max(1, ...entries.map(([, v]) => v));

  return (
    <section className="card">
      <h2>{title}</h2>
      {entries.length === 0 ? (
        <p className="muted small">No activity yet.</p>
      ) : (
        <ul className="bars">
          {entries.map(([name, count]) => (
            <li key={name} className={name === me ? 'me' : ''}>
              <span className="bar-label" title={name}>{name === me ? `${name} (you)` : name}</span>
              <span className="bar-track">
                <span className="bar-fill" style={{ width: `${(count / max) * 100}%` }} />
              </span>
              <span className="bar-value">{count}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
