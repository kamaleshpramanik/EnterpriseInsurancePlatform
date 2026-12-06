import { label } from '../format';

// Status colours are reserved for state, with the word always shown (never colour alone).
const TONE: Record<string, 'good' | 'warning' | 'critical' | 'neutral' | 'info'> = {
  ACTIVE: 'good', VERIFIED: 'good', APPROVED: 'good',
  PENDING: 'warning', FILED: 'info', UNDER_REVIEW: 'warning',
  CANCELLED: 'critical', REJECTED: 'critical',
  EXPIRED: 'neutral', CLOSED: 'neutral',
};

export default function StatusBadge({ status }: { status: string }) {
  return <span className={`badge badge-${TONE[status] ?? 'neutral'}`}>{label(status)}</span>;
}
