import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { ErrorNotice } from '../components/ui';
import { useAuth } from '../lib/auth';
import { AuthShell } from './Login';

export default function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ displayName: '', email: '', password: '' });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await register(form);
      navigate('/', { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthShell
      title="Create your account"
      footer={<>Already have one? <Link className="font-medium text-indigo-600 hover:underline" to="/login">Sign in</Link></>}
    >
      <form className="space-y-4" onSubmit={submit}>
        <ErrorNotice error={error} />
        <div>
          <label className="label" htmlFor="displayName">Your name</label>
          <input id="displayName" className="input" required maxLength={120} value={form.displayName} onChange={set('displayName')} />
        </div>
        <div>
          <label className="label" htmlFor="email">Work email</label>
          <input id="email" className="input" type="email" required value={form.email} onChange={set('email')} />
          {error?.fields?.email && <p className="mt-1 text-xs text-rose-600">{error.fields.email}</p>}
        </div>
        <div>
          <label className="label" htmlFor="password">Password</label>
          <input id="password" className="input" type="password" required minLength={8} value={form.password} onChange={set('password')} />
          <p className="mt-1 text-xs text-slate-500">At least 8 characters.</p>
        </div>
        <button className="btn-primary w-full" type="submit" disabled={busy}>
          {busy ? 'Creating…' : 'Create account'}
        </button>
        <p className="text-xs text-slate-500">New accounts can submit requests. An admin can make you a reviewer.</p>
      </form>
    </AuthShell>
  );
}
