import { useEffect, useState } from 'react';
import { errorMessage, pricing } from '../api';
import { ColumnChart, HBarChart } from '../components/Charts';
import ErrorBanner from '../components/ErrorBanner';
import StatTile from '../components/StatTile';
import StatusBadge from '../components/StatusBadge';
import { compactMoney, money, percent } from '../format';
import type { MonthRow, ProductRow, Summary } from '../types';

export default function DashboardPage() {
  const [summary, setSummary] = useState<Summary | null>(null);
  const [products, setProducts] = useState<ProductRow[]>([]);
  const [months, setMonths] = useState<MonthRow[]>([]);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([
      pricing.get<Summary>('/analytics/summary/'),
      pricing.get<ProductRow[]>('/analytics/premium-by-product/'),
      pricing.get<MonthRow[]>('/analytics/claims-by-month/'),
    ]).then(([s, p, m]) => {
      setSummary(s.data);
      setProducts(p.data);
      setMonths(m.data);
    }).catch((e) => setError(errorMessage(e)));
  }, []);

  const monthLabel = (ym: string) =>
    new Date(ym + '-01T00:00:00').toLocaleDateString('en-IN', { month: 'short' });

  return (
    <>
      <header className="page-head">
        <div>
          <h1>Dashboard</h1>
          <p className="muted">Live figures from policies and claims, refreshed every minute</p>
        </div>
      </header>
      <ErrorBanner message={error} />
      {summary && (
        <>
          <section className="tiles">
            <StatTile label="Gross written premium" value={compactMoney(summary.gross_written_premium)} note="Active and expired policies" />
            <StatTile label="Loss ratio" value={percent(summary.loss_ratio)} note={`${money(summary.paid_losses)} paid on approved claims`} />
            <StatTile label="Active policies" value={String(summary.policies.active)} note={`${summary.policies.total} policies in total`} />
            <StatTile label="Open claims" value={String(summary.claims.open)} note={`${summary.claims.total} claims in total`} />
            <StatTile label="Customers" value={String(summary.customers.total)} note={`${summary.customers.by_kyc_status.PENDING ?? 0} awaiting KYC`} />
            <StatTile label="Avg. claim decision" value={`${summary.average_decision_hours.toFixed(1)} h`} note="Filed to approved or rejected" />
          </section>

          <section className="grid-2">
            <div className="card">
              <h3>Gross written premium by product</h3>
              <HBarChart
                valueLabel="Gross written premium"
                format={compactMoney}
                data={products.map((p) => ({ label: p.product_code, value: p.gross_written_premium,
                  detail: `loss ratio ${percent(p.loss_ratio)}` }))} />
            </div>
            <div className="card">
              <h3>Claims filed per month</h3>
              <ColumnChart
                valueLabel="Claims"
                integer
                format={(v) => String(Math.round(v))}
                data={months.map((m) => ({ label: monthLabel(m.month), value: m.claims,
                  detail: `${money(m.claimed)} claimed` }))} />
            </div>
          </section>

          <section className="grid-2">
            <div className="card">
              <h3>Loss ratio by product</h3>
              <table className="table">
                <thead><tr><th>Product</th><th className="num">Active</th><th className="num">Premium</th><th className="num">Paid losses</th><th className="num">Loss ratio</th></tr></thead>
                <tbody>
                  {products.map((p) => (
                    <tr key={p.product_code}>
                      <td>{p.product_code}</td>
                      <td className="num">{p.active_policies}</td>
                      <td className="num">{money(p.gross_written_premium)}</td>
                      <td className="num">{money(p.paid_losses)}</td>
                      <td className="num">{percent(p.loss_ratio)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="card">
              <h3>Pipeline by status</h3>
              <div className="status-columns">
                <StatusList title="Policies" counts={summary.policies.by_status} />
                <StatusList title="Claims" counts={summary.claims.by_status} />
              </div>
            </div>
          </section>
        </>
      )}
    </>
  );
}

function StatusList({ title, counts }: { title: string; counts: Record<string, number> }) {
  return (
    <div>
      <div className="small muted">{title}</div>
      <ul className="status-list">
        {Object.entries(counts).sort((a, b) => b[1] - a[1]).map(([status, n]) => (
          <li key={status}><StatusBadge status={status} /><span className="num">{n}</span></li>
        ))}
      </ul>
    </div>
  );
}
