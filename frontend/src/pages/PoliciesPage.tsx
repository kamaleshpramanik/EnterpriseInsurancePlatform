import { FormEvent, useEffect, useState } from 'react';
import { core, errorMessage, pricing } from '../api';
import { useAuth } from '../auth';
import ErrorBanner from '../components/ErrorBanner';
import Modal from '../components/Modal';
import Pager from '../components/Pager';
import StatusBadge from '../components/StatusBadge';
import { addDays, date, money, percent, today } from '../format';
import type { Customer, Page, Policy, PolicyStatus, Quote } from '../types';
import { usePaged } from '../usePaged';

export default function PoliciesPage() {
  const { can } = useAuth();
  const [status, setStatus] = useState<PolicyStatus | ''>('');
  const [creating, setCreating] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);
  const list = usePaged<Policy>('/policies', { status });

  const act = async (p: Policy, action: 'activate' | 'cancel' | 'renew') => {
    if (action === 'cancel' && !window.confirm(`Cancel ${p.policyNumber}?`)) return;
    setActionError(null);
    try {
      await core.post(`/policies/${p.id}/${action}`);
      list.reload();
    } catch (e) {
      setActionError(errorMessage(e));
    }
  };

  return (
    <>
      <header className="page-head">
        <div>
          <h1>Policies</h1>
          <p className="muted">Issue, activate, cancel and renew. Premiums come from the pricing service.</p>
        </div>
        {can('AGENT') && <button className="btn btn-primary" onClick={() => setCreating(true)}>New policy</button>}
      </header>
      <div className="filters">
        <select value={status} onChange={(e) => setStatus(e.target.value as PolicyStatus | '')}>
          <option value="">All statuses</option>
          <option value="PENDING">Pending</option>
          <option value="ACTIVE">Active</option>
          <option value="CANCELLED">Cancelled</option>
          <option value="EXPIRED">Expired</option>
        </select>
      </div>
      <ErrorBanner message={list.error || actionError} />
      <div className="card flush">
        <table className="table">
          <thead><tr><th>Policy</th><th>Customer</th><th>Product</th><th>Cover period</th><th className="num">Coverage</th><th className="num">Premium</th><th>Status</th><th /></tr></thead>
          <tbody>
            {list.data?.items.map((p) => (
              <tr key={p.id}>
                <td><strong>{p.policyNumber}</strong>{p.renewedFromId && <div className="small muted">Renewal</div>}</td>
                <td>{p.customerName}</td>
                <td>{p.productCode}</td>
                <td>{date(p.effectiveDate)} – {date(p.expiryDate)}</td>
                <td className="num">{money(p.coverageAmount)}</td>
                <td className="num">{money(p.premium)}</td>
                <td><StatusBadge status={p.status} /></td>
                <td className="actions">
                  {can('UNDERWRITER') && p.status === 'PENDING' && <button className="btn btn-small" onClick={() => act(p, 'activate')}>Activate</button>}
                  {can('AGENT') && (p.status === 'ACTIVE' || p.status === 'EXPIRED') && <button className="btn btn-small" onClick={() => act(p, 'renew')}>Renew</button>}
                  {can('UNDERWRITER') && (p.status === 'PENDING' || p.status === 'ACTIVE') && <button className="btn btn-small btn-danger" onClick={() => act(p, 'cancel')}>Cancel</button>}
                </td>
              </tr>
            ))}
            {list.data?.items.length === 0 && <tr><td colSpan={8} className="empty">No policies match.</td></tr>}
          </tbody>
        </table>
        {list.data && <Pager page={list.page} totalPages={list.data.totalPages} totalItems={list.data.totalItems} onPage={list.setPage} />}
      </div>
      {creating && <NewPolicy onClose={() => setCreating(false)} onSaved={() => { setCreating(false); list.reload(); }} />}
    </>
  );
}

function NewPolicy({ onClose, onSaved }: { onClose: () => void; onSaved: () => void }) {
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [products, setProducts] = useState<string[]>([]);
  const start = addDays(today(), 1);
  const [form, setForm] = useState({ customerId: '', productCode: '', effectiveDate: start, expiryDate: addDays(start, 364), coverageAmount: '500000' });
  const [quote, setQuote] = useState<Quote | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    core.get<Page<Customer>>('/customers', { params: { kycStatus: 'VERIFIED', size: 100, sort: 'lastName' } })
      .then((r) => setCustomers(r.data.items)).catch((e) => setError(errorMessage(e)));
    pricing.get<{ products: { product_code: string }[] }>('/premium/products/')
      .then((r) => {
        const codes = r.data.products.map((p) => p.product_code);
        setProducts(codes);
        setForm((f) => ({ ...f, productCode: f.productCode || codes[0] || '' }));
      }).catch((e) => setError(errorMessage(e)));
  }, []);

  // Re-quote whenever the inputs change, so the agent sees the price before issuing.
  useEffect(() => {
    const customer = customers.find((c) => String(c.id) === form.customerId);
    if (!customer || !form.productCode || !(Number(form.coverageAmount) > 0)) { setQuote(null); return; }
    const t = setTimeout(() => {
      pricing.post<Quote>('/premium/calculate/', {
        product_code: form.productCode, coverage_amount: Number(form.coverageAmount),
        date_of_birth: customer.dateOfBirth, effective_date: form.effectiveDate, expiry_date: form.expiryDate,
      }).then((r) => { setQuote(r.data); setError(null); })
        .catch((e) => { setQuote(null); setError(errorMessage(e)); });
    }, 300);
    return () => clearTimeout(t);
  }, [form, customers]);

  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setForm({ ...form, [k]: e.target.value });

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await core.post('/policies', { ...form, customerId: Number(form.customerId), coverageAmount: Number(form.coverageAmount) });
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <Modal title="New policy" onClose={onClose} wide>
      <form onSubmit={submit} className="form">
        <ErrorBanner message={error} />
        <div className="row">
          <label className="field">Customer (KYC verified)
            <select value={form.customerId} onChange={set('customerId')} required>
              <option value="">Choose…</option>
              {customers.map((c) => <option key={c.id} value={c.id}>{c.firstName} {c.lastName} · {c.email}</option>)}
            </select>
          </label>
          <label className="field">Product
            <select value={form.productCode} onChange={set('productCode')} required>
              {products.map((p) => <option key={p} value={p}>{p}</option>)}
            </select>
          </label>
        </div>
        <div className="row">
          <label className="field">Effective date<input type="date" value={form.effectiveDate} onChange={set('effectiveDate')} required /></label>
          <label className="field">Expiry date<input type="date" value={form.expiryDate} onChange={set('expiryDate')} required /></label>
          <label className="field">Coverage (₹)<input type="number" min={1000} step={1000} value={form.coverageAmount} onChange={set('coverageAmount')} required /></label>
        </div>
        {quote && (
          <div className="quote">
            <div className="quote-total"><span>Premium</span><strong>{money(quote.total_premium)}</strong></div>
            <dl>
              <dt>Base premium</dt><dd>{money(quote.base_premium)}</dd>
              <dt>Age factor</dt><dd>×{quote.age_factor}{quote.age != null && ` (age ${quote.age})`}</dd>
              <dt>Term</dt><dd>{quote.term_days} days (×{quote.term_factor})</dd>
              <dt>Net premium</dt><dd>{money(quote.net_premium)}</dd>
              <dt>Tax ({percent(quote.tax_percent / 100)})</dt><dd>{money(quote.tax)}</dd>
            </dl>
          </div>
        )}
        <footer className="modal-foot">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={!quote}>Issue policy</button>
        </footer>
      </form>
    </Modal>
  );
}
