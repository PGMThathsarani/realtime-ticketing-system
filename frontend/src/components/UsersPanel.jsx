import { useEffect, useState } from 'react';
import { api } from '../api';

/** Admin view: list of registered users. */
export default function UsersPanel() {
  const [users, setUsers] = useState([]);
  const [error, setError] = useState('');

  const load = () => {
    setError('');
    api.getUsers().then(setUsers).catch((e) => setError(e.message));
  };

  useEffect(load, []);

  const count = (role) => users.filter((u) => u.role === role).length;

  return (
    <section className="card">
      <div className="row-between">
        <h2>Registered users</h2>
        <button className="link" onClick={load}>refresh</button>
      </div>
      <p className="muted small">
        {count('VENDOR')} vendors · {count('CUSTOMER')} customers · {count('ADMIN')} admin
      </p>
      {error && <p className="error-text">{error}</p>}
      <ul className="user-list">
        {users.map((u) => (
          <li key={u.id}>
            <span className={`role-tag role-${u.role.toLowerCase()}`}>{u.role.toLowerCase()}</span>
            <span>{u.fullName}</span>
            <span className="muted small">@{u.username}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}
