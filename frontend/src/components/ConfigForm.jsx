import { useEffect, useState } from 'react';

const FIELDS = [
  { name: 'eventName', label: 'Event name', type: 'text' },
  { name: 'ticketPrice', label: 'Ticket price (LKR)', type: 'number', min: 0, step: '0.01' },
  { name: 'totalTickets', label: 'Total tickets', type: 'number', min: 1 },
  { name: 'maxTicketCapacity', label: 'Max pool capacity', type: 'number', min: 1 },
  { name: 'vendorCount', label: 'Simulated vendors (0 = only real)', type: 'number', min: 0, max: 50 },
  { name: 'customerCount', label: 'Simulated customers (0 = only real)', type: 'number', min: 0, max: 100 },
  { name: 'releaseIntervalMs', label: 'Release interval (ms)', type: 'number', min: 0 },
  { name: 'purchaseIntervalMs', label: 'Purchase interval (ms)', type: 'number', min: 0 },
];

export default function ConfigForm({ config, disabled, onSave }) {
  const [form, setForm] = useState(config);
  const [localError, setLocalError] = useState('');
  const [saved, setSaved] = useState(false);

  useEffect(() => setForm(config), [config]);

  const update = (name) => (e) => {
    setSaved(false);
    const { value } = e.target;
    setForm((f) => ({ ...f, [name]: value }));
  };

  const submit = async (e) => {
    e.preventDefault();
    const payload = { ...form };
    FIELDS.filter((f) => f.type === 'number').forEach((f) => {
      payload[f.name] = Number(payload[f.name]);
    });
    if (payload.maxTicketCapacity > payload.totalTickets) {
      setLocalError('Max pool capacity cannot be larger than total tickets');
      return;
    }
    setLocalError('');
    const ok = await onSave(payload);
    setSaved(ok);
  };

  return (
    <form className="card config" onSubmit={submit}>
      <h2>Configuration</h2>
      {FIELDS.map((f) => (
        <label key={f.name} className="field">
          <span>{f.label}</span>
          <input
            type={f.type}
            min={f.min}
            max={f.max}
            step={f.step}
            value={form[f.name] ?? ''}
            onChange={update(f.name)}
            disabled={disabled}
            required
          />
        </label>
      ))}
      {localError && <p className="error-text">{localError}</p>}
      <button type="submit" className="btn primary full" disabled={disabled}>
        {saved ? '✓ Saved' : 'Save configuration'}
      </button>
      {disabled && <p className="muted small">Stop the session to change settings.</p>}
    </form>
  );
}
