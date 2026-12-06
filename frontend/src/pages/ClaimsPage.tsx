import { FormEvent, useEffect, useState } from 'react';
import { core, errorMessage } from '../api';
import { useAuth } from '../auth';
import ErrorBanner from '../components/ErrorBanner';
import Modal from '../components/Modal';
import Pager from '../components/Pager';
import StatusBadge from '../components/StatusBadge';
import { date, dateTime, label, money, today } from '../format';
import type { Claim, ClaimEvent, ClaimStatus, Page, Policy, User } from '../types';
import { usePaged } from '../usePaged';

export default function ClaimsPage() {
  const { can } = useAuth();
  const [status, setStatus] = useState<ClaimStatus | ''>('');
  const [filing, setFiling] = useState(false);
  const [open, setOpen] = useState<Claim | null>(null);
  const list = usePaged<Claim>('/claims', { status });

  return (
    <>
      <header className="page-head">
        <div>
          <h1>Claims</h1>
          <p className="muted">Filed → under review → approved or rejected → closed. Click a claim for its audit trail.</p>
        </div>
        {can('AGENT') && <button className="btn btn-primary" onClick={() => setFiling(true)}>File claim</button>}
      </header>
      <div className="filters">
        <select value={status} onChange={(e) => setStatus(e.target.value as ClaimStatus | '')}>
          <option value="">All statuses</option>
          {(['FILED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'CLOSED'] as const).map((s) => <option key={s} value={s}>{label(s)}</option>)}
        </select>
      </div>
      <ErrorBanner message={list.error} />
      <div className="card flush">
        <table className="table clickable">
          <thead><tr><th>Claim</th><th>Policy</th><th>Incident</th><th className="num">Loss</th><th>Adjuster</th><th>Status</th></tr></thead>
          <tbody>
            {list.data?.items.map((c) => (
              <tr key={c.id} onClick={() => setOpen(c)} tabIndex={0} onKeyDown={(e) => e.key === 'Enter' && setOpen(c)}>
                <td><strong>{c.claimNumber}</strong><div className="small muted ellipsis">{c.description}</div></td>
                <td>{c.policyNumber}</td>
                <td>{date(c.incidentDate)}</td>
                <td className="num">{money(c.lossAmount)}</td>
                <td>{c.adjusterName || '—'}</td>
                <td><StatusBadge status={c.status} /></td>
              </tr>
            ))}
            {list.data?.items.length === 0 && <tr><td colSpan={6} className="empty">No claims match.</td></tr>}
          </tbody>
        </table>
        {list.data && <Pager page={list.page} totalPages={list.data.totalPages} totalItems={list.data.totalItems} onPage={list.setPage} />}
      </div>
      {filing && <FileClaim onClose={() => setFiling(false)} onSaved={() => { setFiling(false); list.reload(); }} />}
      {open && <ClaimDetail claim={open} onClose={() => setOpen(null)} onChanged={(c) => { setOpen(c); list.reload(); }} />}
    </>
  );
}

function FileClaim({ onClose, onSaved }: { onClose: () => void; onSaved: () => void }) {
  const [policies, setPolicies] = useState<Policy[]>([]);
  const [form, setForm] = useState({ policyId: '', incidentDate: today(), lossAmount: '', description: '' });
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    core.get<Page<Policy>>('/policies', { params: { status: 'ACTIVE', size: 100 } })
      .then((r) => setPolicies(r.data.items)).catch((e) => setError(errorMessage(e)));
  }, []);

  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>) =>
    setForm({ ...form, [k]: e.target.value });

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await core.post('/claims', { ...form, policyId: Number(form.policyId), lossAmount: Number(form.lossAmount) });
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  const selected = policies.find((p) => String(p.id) === form.policyId);
  return (
    <Modal title="File a claim" onClose={onClose}>
      <form onSubmit={submit} className="form">
        <ErrorBanner message={error} />
        <label className="field">Policy (active)
          <select value={form.policyId} onChange={set('policyId')} required>
            <option value="">Choose…</option>
            {policies.map((p) => <option key={p.id} value={p.id}>{p.policyNumber} · {p.customerName} · {p.productCode}</option>)}
          </select>
        </label>
        {selected && <p className="small muted">Covered {date(selected.effectiveDate)} – {date(selected.expiryDate)}, up to {money(selected.coverageAmount)}</p>}
        <div className="row">
          <label className="field">Incident date<input type="date" value={form.incidentDate} max={today()} onChange={set('incidentDate')} required /></label>
          <label className="field">Loss amount (₹)<input type="number" min={1} step="0.01" value={form.lossAmount} onChange={set('lossAmount')} required /></label>
        </div>
        <label className="field">What happened<textarea rows={3} value={form.description} onChange={set('description')} /></label>
        <footer className="modal-foot">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary">File claim</button>
        </footer>
      </form>
    </Modal>
  );
}

function ClaimDetail({ claim, onClose, onChanged }: { claim: Claim; onClose: () => void; onChanged: (c: Claim) => void }) {
  const { user, can } = useAuth();
  const [events, setEvents] = useState<ClaimEvent[]>([]);
  const [adjusters, setAdjusters] = useState<User[]>([]);
  const [adjusterId, setAdjusterId] = useState('');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    core.get<ClaimEvent[]>(`/claims/${claim.id}/events`).then((r) => setEvents(r.data)).catch((e) => setError(errorMessage(e)));
  }, [claim]);

  const canAssign = can('UNDERWRITER') && (claim.status === 'FILED' || claim.status === 'UNDER_REVIEW');
  useEffect(() => {
    if (!canAssign) return;
    core.get<User[]>('/users', { params: { role: 'CLAIMS_ADJUSTER' } }).then((r) => {
      setAdjusters(r.data);
      setAdjusterId(String(claim.adjusterId ?? r.data[0]?.id ?? ''));
    }).catch((e) => setError(errorMessage(e)));
  }, [canAssign, claim.adjusterId]);

  const isDecider = user?.role === 'ADMIN' || (user?.role === 'CLAIMS_ADJUSTER' && user.id === claim.adjusterId);

  const run = async (action: string, body?: object) => {
    setError(null);
    try {
      const r = await core.post<Claim>(`/claims/${claim.id}/${action}`, body ?? {});
      setNotes('');
      onChanged(r.data);
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <Modal title={claim.claimNumber} onClose={onClose} wide>
      <ErrorBanner message={error} />
      <div className="detail-grid">
        <div>
          <dl className="facts">
            <dt>Status</dt><dd><StatusBadge status={claim.status} /></dd>
            <dt>Policy</dt><dd>{claim.policyNumber}</dd>
            <dt>Incident date</dt><dd>{date(claim.incidentDate)}</dd>
            <dt>Loss amount</dt><dd>{money(claim.lossAmount)}</dd>
            <dt>Adjuster</dt><dd>{claim.adjusterName || 'Not assigned'}</dd>
            <dt>Description</dt><dd>{claim.description || '—'}</dd>
          </dl>

          {canAssign && (
            <div className="action-box">
              <label className="field">Assign adjuster
                <select value={adjusterId} onChange={(e) => setAdjusterId(e.target.value)}>
                  {adjusters.map((a) => <option key={a.id} value={a.id}>{a.fullName}</option>)}
                </select>
              </label>
              <button className="btn" disabled={!adjusterId} onClick={() => run('assign', { adjusterId: Number(adjusterId) })}>
                {claim.adjusterId ? 'Reassign' : 'Assign'}
              </button>
            </div>
          )}

          {claim.status === 'UNDER_REVIEW' && isDecider && (
            <div className="action-box">
              <label className="field">Decision notes (required to reject)
                <textarea rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} />
              </label>
              <div className="btn-row">
                <button className="btn btn-primary" onClick={() => run('approve', { notes })}>Approve</button>
                <button className="btn btn-danger" onClick={() => run('reject', { notes })}>Reject</button>
              </div>
            </div>
          )}
          {claim.status === 'UNDER_REVIEW' && !isDecider && user?.role === 'CLAIMS_ADJUSTER' &&
            <p className="small muted">Only the assigned adjuster can decide this claim.</p>}

          {(claim.status === 'APPROVED' || claim.status === 'REJECTED') && can('CLAIMS_ADJUSTER') && (
            <div className="action-box">
              <button className="btn" onClick={() => run('close', { notes: notes || null })}>Close claim</button>
            </div>
          )}
        </div>

        <div>
          <h3>Audit trail</h3>
          <ol className="timeline">
            {events.map((e) => (
              <li key={e.id}>
                <div className="timeline-head"><strong>{label(e.eventType)}</strong><span className="muted small">{dateTime(e.timestamp)}</span></div>
                <div className="small">by {e.performedBy}</div>
                {e.notes && <div className="small muted">{e.notes}</div>}
              </li>
            ))}
          </ol>
        </div>
      </div>
    </Modal>
  );
}
