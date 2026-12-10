export default function PoolMeter({ status }) {
  if (!status) return null;
  const { available, maxTicketCapacity, sold, totalTickets } = status;
  const poolPct = maxTicketCapacity ? (available / maxTicketCapacity) * 100 : 0;
  const soldPct = totalTickets ? (sold / totalTickets) * 100 : 0;

  return (
    <section className="card">
      <h2>Ticket pool (shared buffer)</h2>
      <div className="meter-row">
        <span>Pool fill</span>
        <span className="muted">{available} / {maxTicketCapacity}</span>
      </div>
      <div className="meter">
        <div
          className={`meter-fill ${poolPct >= 100 ? 'full' : poolPct === 0 ? 'empty' : ''}`}
          style={{ width: `${poolPct}%` }}
        />
      </div>
      <p className="muted small">
        {poolPct >= 100 && 'Pool is full: vendors are waiting for customers to buy.'}
        {poolPct === 0 && status.state === 'RUNNING' && 'Pool is empty: customers are waiting for vendors.'}
        {poolPct > 0 && poolPct < 100 && 'Vendors and customers are working at the same time.'}
      </p>

      <div className="meter-row">
        <span>Sales progress</span>
        <span className="muted">{soldPct.toFixed(0)}%</span>
      </div>
      <div className="meter">
        <div className="meter-fill sales" style={{ width: `${soldPct}%` }} />
      </div>
    </section>
  );
}
