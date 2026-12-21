import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import { ErrorNotice } from '../components/ui';
import { useAuth } from '../lib/auth';

const DEMO_ACCOUNTS = [
  { email: 'alex@example.com', label: 'Submitter', who: 'Alex Kim' },
  { email: 'jordan@example.com', label: 'Reviewer', who: 'Jordan Lee' },
  { email: 'admin@example.com', label: 'Admin', who: 'Morgan Admin' },
];
const DEMO_PASSWORD = 'Demo123!';
const showDemo = import.meta.env.VITE_DEMO_MODE !== 'false';

export function AuthShell({ title, children, footer }) {
  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-indigo-50 via-white to-slate-100 px-4">
      <div className="w-full max-w-md">
        <div className="mb-8 text-center">
          <img src="/favicon.svg" alt="" className="mx-auto h-12 w-12" />
          <h1 className="mt-4 text-2xl font-semibold tracking-tight">{title}</h1>
          <p className="mt-1 text-sm text-slate-500">Architecture and security reviews for new tools and vendors</p>
        </div>
        <div className="card p-6">{children}</div>
        {footer && <p className="mt-6 text-center text-sm text-slate-500">{footer}</p>}
      </div>
    </div>
  );
}

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function signIn(e, as) {
    e?.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(as?.email ?? email, as ? DEMO_PASSWORD : password);
      navigate(location.state?.from ?? '/', { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthShell
      title="Sign in to ArchReview"
      footer={
        <>
          New here? <Link className="font-medium text-indigo-600 hover:underline" to="/register">Create an account</Link>
        </>
      }
    >
      <form className="space-y-4" onSubmit={signIn}>
        <ErrorNotice error={error} />
        <div>
          <label className="label" htmlFor="email">Email</label>
          <input id="email" className="input" type="email" autoComplete="username" required
            value={email} onChange={(e) => setEmail(e.target.value)} />
        </div>
        <div>
          <label className="label" htmlFor="password">Password</label>
          <input id="password" className="input" type="password" autoComplete="current-password" required
            value={password} onChange={(e) => setPassword(e.target.value)} />
        </div>
        <button className="btn-primary w-full" type="submit" disabled={busy}>
          {busy ? 'Signing in…' : 'Sign in'}
        </button>
      </form>

      {showDemo && (
        <div className="mt-6 border-t border-slate-200 pt-5">
          <p className="mb-3 text-xs font-semibold uppercase tracking-wide text-slate-400">Try a demo account</p>
          <div className="grid grid-cols-3 gap-2">
            {DEMO_ACCOUNTS.map((a) => (
              <button key={a.email} type="button" className="btn-secondary flex-col !gap-0 !py-2" disabled={busy}
                onClick={() => signIn(null, a)}>
                <span>{a.label}</span>
                <span className="text-xs font-normal text-slate-500">{a.who}</span>
              </button>
            ))}
          </div>
        </div>
      )}
    </AuthShell>
  );
}
