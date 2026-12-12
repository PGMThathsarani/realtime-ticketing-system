import { useEffect, useRef, useState } from 'react';
import { api } from '../api';

/** Latest tickets saved in the database. Refreshes when the sold count changes. */
export default function RecentSales({ trigger }) {
  const [sales, setSales] = useState([]);
  const pending = useRef(null);

  useEffect(() => {
    // refresh at most once a second, but always pick up the latest change
    if (pending.current) return;
    pending.current = setTimeout(() => {
      pending.current = null;
      api.getRecentSales().then(setSales).catch(() => {});
    }, 800);
  }, [trigger]);

  useEffect(() => () => clearTimeout(pending.current), []);

  return (
    <section className="card">
      <h2>Recent sales (from database)</h2>
      {sales.length === 0 ? (
        <p className="muted small">No tickets sold yet.</p>
      ) : (
        <table className="table">
          <thead>
            <tr>
              <th>Ticket</th>
              <th>Event</th>
              <th>Price</th>
              <th>Vendor</th>
              <th>Customer</th>
              <th>Sold at</th>
            </tr>
          </thead>
          <tbody>
            {sales.map((t) => (
              <tr key={t.id}>
                <td>#{t.id}</td>
                <td>{t.eventName}</td>
                <td>{Number(t.price).toLocaleString()}</td>
                <td>{t.vendorName}</td>
                <td>{t.customerName}</td>
                <td>{new Date(t.soldAt).toLocaleTimeString()}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}
