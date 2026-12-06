import { FormEvent, useState } from 'react';
import { core, errorMessage } from '../api';
import { useAuth } from '../auth';
import ErrorBanner from '../components/ErrorBanner';
import Modal from '../components/Modal';
import Pager from '../components/Pager';
import StatusBadge from '../components/StatusBadge';
import { date } from '../format';
import type { Customer, KycStatus } from '../types';
import { usePaged } from '../usePaged';

export default function CustomersPage() {
  const { can } = useAuth();
  const [q, setQ] = useState('');
  const [kyc, setKyc] = useState<KycStatus | ''>('');
  const [creating, setCreating] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);
  const list = usePaged<Customer>('/customers', { q, kycStatus: kyc });

  const decide = async (c: Customer, status: KycStatus) => {
    setActionError(null);
    try {
      await core.post(`/customers/${c.id}/kyc`, { status });
      list.reload();
    } catch (e) {
      setActionError(errorMessage(e));
    }
  };

  return (
    <>
      <header className="page-head">
        <div>
          <h1>Customers</h1>
          <p className="muted">Onboarding and KYC. A policy can be issued only after KYC is verified.</p>
        </div>
        {can('AGENT') && <button className="btn btn-primary" onClick={() => setCreating(true)}>Register customer</button>}
      </header>
      <div className="filters">
        <input className="search" placeholder="Search name or email" value={q} onChange={(e) => setQ(e.target.value)} />
        <select value={kyc} onChange={(e) => setKyc(e.target.value as KycStatus | '')}>
          <option value="">All KYC statuses</option>
          <option value="PENDING">Pending</option>
          <option value="VERIFIED">Verified</option>
          <option value="REJECTED">Rejected</option>
        </select>
      </div>
      <ErrorBanner message={list.error || actionError} />
      <div className="card flush">
        <table className="table">
          <thead><tr><th>Name</th><th>Email</th><th>Date of birth</th><th>City / address</th><th>KYC</th><th /></tr></thead>
          <tbody>
            {list.data?.items.map((c) => (
              <tr key={c.id}>
                <td><strong>{c.firstName} {c.lastName}</strong></td>
                <td>{c.email}</td>
                <td>{date(c.dateOfBirth)}</td>
                <td>{c.address || '—'}</td>
                <td><StatusBadge status={c.kycStatus} /></td>
                <td className="actions">
                  {can('UNDERWRITER') && c.kycStatus !== 'VERIFIED' && (
                    <>
                      <button className="btn btn-small" onClick={() => decide(c, 'VERIFIED')}>Verify</button>
                      {c.kycStatus === 'PENDING' &&
                        <button className="btn btn-small btn-danger" onClick={() => decide(c, 'REJECTED')}>Reject</button>}
                    </>
                  )}
                </td>
              </tr>
            ))}
            {list.data?.items.length === 0 && <tr><td colSpan={6} className="empty">No customers match.</td></tr>}
          </tbody>
        </table>
        {list.data && <Pager page={list.page} totalPages={list.data.totalPages} totalItems={list.data.totalItems} onPage={list.setPage} />}
      </div>
      {creating && <RegisterCustomer onClose={() => setCreating(false)} onSaved={() => { setCreating(false); list.reload(); }} />}
    </>
  );
}

function RegisterCustomer({ onClose, onSaved }: { onClose: () => void; onSaved: () => void }) {
  const [form, setForm] = useState({ firstName: '', lastName: '', email: '', dateOfBirth: '', phone: '', address: '' });
  const [error, setError] = useState<string | null>(null);
  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await core.post('/customers', { ...form, phone: form.phone || null, address: form.address || null });
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <Modal title="Register customer" onClose={onClose}>
      <form onSubmit={submit} className="form">
        <ErrorBanner message={error} />
        <div className="row">
          <label className="field">First name<input value={form.firstName} onChange={set('firstName')} required /></label>
          <label className="field">Last name<input value={form.lastName} onChange={set('lastName')} required /></label>
        </div>
        <label className="field">Email<input type="email" value={form.email} onChange={set('email')} required /></label>
        <div className="row">
          <label className="field">Date of birth<input type="date" value={form.dateOfBirth} onChange={set('dateOfBirth')} required /></label>
          <label className="field">Phone<input value={form.phone} onChange={set('phone')} /></label>
        </div>
        <label className="field">Address<input value={form.address} onChange={set('address')} /></label>
        <footer className="modal-foot">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary">Register</button>
        </footer>
      </form>
    </Modal>
  );
}
