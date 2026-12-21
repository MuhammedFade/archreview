import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { ErrorNotice, PageHeader, Spinner } from '../components/ui';
import { api } from '../lib/api';
import { AUTH_LABELS, CLASSIFICATION_LABELS, HOSTING_LABELS } from '../lib/format';

const EMPTY = {
  title: '',
  vendor: '',
  purpose: '',
  dataClassification: 'INTERNAL',
  hostingModel: 'SAAS',
  authModel: 'SSO_OIDC',
  integrations: '',
  expectedUsers: '',
};

const CLASSIFICATION_HELP = {
  PUBLIC: 'Already public or meant to be.',
  INTERNAL: 'Everyday business information.',
  CONFIDENTIAL: 'Customer, financial or employee data. Needs a diagram or security document to submit.',
  RESTRICTED: 'Highly sensitive data such as payment or health records. Needs a diagram or security document to submit.',
};

function Field({ id, label, error, hint, children }) {
  return (
    <div>
      <label className="label" htmlFor={id}>{label}</label>
      {children}
      {hint && !error && <p className="mt-1 text-xs text-slate-500">{hint}</p>}
      {error && <p className="mt-1 text-xs text-rose-600">{error}</p>}
    </div>
  );
}

export default function RequestForm() {
  const { id } = useParams();
  const editing = Boolean(id);
  const navigate = useNavigate();
  const [form, setForm] = useState(editing ? null : EMPTY);
  const [version, setVersion] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!editing) return;
    api
      .getRequest(id)
      .then((r) => {
        setVersion(r.version);
        setForm({
          title: r.title,
          vendor: r.vendor,
          purpose: r.purpose,
          dataClassification: r.dataClassification,
          hostingModel: r.hostingModel,
          authModel: r.authModel,
          integrations: r.integrations ?? '',
          expectedUsers: r.expectedUsers ?? '',
        });
      })
      .catch(setError);
  }, [editing, id]);

  if (!form) return error ? <ErrorNotice error={error} /> : <Spinner />;
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const fieldError = (key) => error?.fields?.[key];

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    const body = { ...form, expectedUsers: form.expectedUsers === '' ? null : Number(form.expectedUsers) };
    try {
      const saved = editing ? await api.updateRequest(id, { ...body, version }) : await api.createRequest(body);
      navigate(`/requests/${saved.id}`);
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  return (
    <>
      <PageHeader
        title={editing ? 'Edit request' : 'New review request'}
        subtitle={editing ? null : 'Describe the tool, vendor or system you want to adopt. You can save it as a draft and submit when ready.'}
      />
      <form onSubmit={submit} className="card max-w-3xl space-y-5 p-6">
        <ErrorNotice error={error} />
        <div className="grid gap-5 sm:grid-cols-2">
          <Field id="title" label="What are you adopting?" error={fieldError('title')}>
            <input id="title" className="input" required maxLength={200} placeholder="e.g. Customer survey platform"
              value={form.title} onChange={set('title')} />
          </Field>
          <Field id="vendor" label="Vendor or product" error={fieldError('vendor')}>
            <input id="vendor" className="input" required maxLength={200} value={form.vendor} onChange={set('vendor')} />
          </Field>
        </div>
        <Field id="purpose" label="Business purpose" error={fieldError('purpose')} hint="Who will use it and what problem it solves.">
          <textarea id="purpose" className="input min-h-28" required maxLength={5000} value={form.purpose} onChange={set('purpose')} />
        </Field>
        <div className="grid gap-5 sm:grid-cols-3">
          <Field id="dataClassification" label="Most sensitive data it handles" hint={CLASSIFICATION_HELP[form.dataClassification]}>
            <select id="dataClassification" className="input" value={form.dataClassification} onChange={set('dataClassification')}>
              {Object.entries(CLASSIFICATION_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </Field>
          <Field id="hostingModel" label="Hosting">
            <select id="hostingModel" className="input" value={form.hostingModel} onChange={set('hostingModel')}>
              {Object.entries(HOSTING_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </Field>
          <Field id="authModel" label="How users sign in">
            <select id="authModel" className="input" value={form.authModel} onChange={set('authModel')}>
              {Object.entries(AUTH_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </Field>
        </div>
        <div className="grid gap-5 sm:grid-cols-3">
          <div className="sm:col-span-2">
            <Field id="integrations" label="Integrations" error={fieldError('integrations')}
              hint="Systems it connects to and what data flows between them.">
              <textarea id="integrations" className="input min-h-20" maxLength={2000} value={form.integrations} onChange={set('integrations')} />
            </Field>
          </div>
          <Field id="expectedUsers" label="Expected users" error={fieldError('expectedUsers')}>
            <input id="expectedUsers" className="input" type="number" min={0} value={form.expectedUsers} onChange={set('expectedUsers')} />
          </Field>
        </div>
        <div className="flex justify-end gap-2 border-t border-slate-100 pt-5">
          <Link className="btn-secondary" to={editing ? `/requests/${id}` : '/requests'}>Cancel</Link>
          <button className="btn-primary" type="submit" disabled={busy}>
            {busy ? 'Saving…' : editing ? 'Save changes' : 'Save draft'}
          </button>
        </div>
      </form>
    </>
  );
}
