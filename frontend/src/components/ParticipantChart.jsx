export default function ParticipantChart({ title, data, label }) {
  const entries = Object.entries(data ?? {});
  const max = Math.max(1, ...entries.map(([, v]) => v));

  return (
    <section className="card">
      <h2>{title}</h2>
      {entries.length === 0 ? (
        <p className="muted small">No activity yet. Press Start.</p>
      ) : (
        <ul className="bars">
          {entries.map(([id, count]) => (
            <li key={id}>
              <span className="bar-label">{label} {id}</span>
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
