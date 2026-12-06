import { FormEvent, useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { errorMessage } from '../api';
import { useAuth } from '../auth';
import ErrorBanner from '../components/ErrorBanner';

const DEMO = [
  { username: 'admin', role: 'Admin: everything' },
  { username: 'agent', role: 'Agent: customers, policies, claims' },
  { username: 'underwriter', role: 'Underwriter: KYC, activation' },
  { username: 'adjuster', role: 'Claims adjuster: decide claims' },
];

export default function LoginPage() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const [username, setUsername] = useState('agent');
  const [password, setPassword] = useState('demo123');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to="/" replace />;

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(username, password);
      navigate('/');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="login-wrap">
      <form className="card login-card" onSubmit={submit}>
        <div className="brand brand-lg"><span className="brand-mark" aria-hidden>◆</span> Enterprise Insurance</div>
        <p className="muted">Policy, claims and pricing platform</p>
        <ErrorBanner message={error} />
        <label className="field">Username
          <input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" required />
        </label>
        <label className="field">Password
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" required />
        </label>
        <button className="btn btn-primary btn-block" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
        <div className="demo-users">
          <div className="small muted">Demo users (password <code>demo123</code>)</div>
          {DEMO.map((d) => (
            <button type="button" key={d.username} className="demo-user" onClick={() => { setUsername(d.username); setPassword('demo123'); }}>
              <strong>{d.username}</strong><span className="muted small">{d.role}</span>
            </button>
          ))}
        </div>
      </form>
    </div>
  );
}
