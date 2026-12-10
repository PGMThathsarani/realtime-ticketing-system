export default function StatsCards({ status }) {
  const s = status ?? {};
  const cards = [
    { label: 'Total tickets', value: s.totalTickets },
    { label: 'Released', value: s.released },
    { label: 'Sold', value: s.sold, accent: true },
    { label: 'In pool now', value: s.available },
    { label: 'Still to release', value: s.remainingToRelease },
    { label: 'Peak pool size', value: s.peakPoolSize },
  ];

  return (
    <section className="stats">
      {cards.map((c) => (
        <div key={c.label} className={`card stat ${c.accent ? 'accent' : ''}`}>
          <div className="stat-value">{c.value ?? '–'}</div>
          <div className="stat-label">{c.label}</div>
        </div>
      ))}
    </section>
  );
}
