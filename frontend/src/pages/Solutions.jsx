import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { RiskBadge } from '../components/Badges';
import { Tags } from '../components/IntakeView';
import { EmptyState, ErrorNotice, PageHeader, Spinner } from '../components/ui';
import { api } from '../lib/api';
import { CLASSIFICATION_LABELS, formatDate } from '../lib/format';
import { APPLICATION_TYPE_LABELS, PRODUCT_TYPE_LABELS, USER_TYPE_LABELS } from '../lib/intake';

function Toggle({ on, onClick, children }) {
  return (
    <button type="button" aria-pressed={on} onClick={onClick}
      className={`rounded-full border px-3 py-1 text-sm transition ${
        on ? 'border-indigo-600 bg-indigo-600 text-white' : 'border-slate-300 bg-white text-slate-700 hover:border-indigo-400'}`}>
      {children}
    </button>
  );
}

/** Every approved solution, so people can reuse what's already been through review. */
export default function Solutions() {
  const [params, setParams] = useSearchParams();
  const [items, setItems] = useState(null);
  const [error, setError] = useState(null);
  const [search, setSearch] = useState(params.get('q') ?? '');

  const productTypes = params.getAll('productType');
  const data = params.getAll('data');
  const usesAi = params.get('usesAi');

  useEffect(() => {
    let current = true;
    api
      .listSolutions({ q: params.get('q'), productType: params.getAll('productType'), data: params.getAll('data'), usesAi: params.get('usesAi') })
      .then((r) => current && setItems(r))
      .catch((e) => current && setError(e));
    return () => {
      current = false;
    };
  }, [params]);

  function toggle(key, value) {
    const next = new URLSearchParams(params);
    const values = next.getAll(key);
    next.delete(key);
    (values.includes(value) ? values.filter((v) => v !== value) : [...values, value]).forEach((v) => next.append(key, v));
    setParams(next, { replace: true });
  }

  function setAi(value) {
    const next = new URLSearchParams(params);
    if (usesAi === value) next.delete('usesAi');
    else next.set('usesAi', value);
    setParams(next, { replace: true });
  }

  return (
    <>
      <PageHeader title="Approved solutions"
        subtitle="Everything that has passed review. Check here before you request something new: an approved tool may already solve your problem." />
      <div className="card mb-6 space-y-4 p-4">
        <form role="search" onSubmit={(e) => {
          e.preventDefault();
          const next = new URLSearchParams(params);
          if (search.trim()) next.set('q', search.trim());
          else next.delete('q');
          setParams(next, { replace: true });
        }}>
          <input className="input" type="search" aria-label="Search approved solutions" placeholder="Search by name, vendor or problem"
            value={search} onChange={(e) => setSearch(e.target.value)} />
        </form>
        <div className="flex flex-wrap items-center gap-2" role="group" aria-label="Product type">
          <span className="mr-1 text-xs font-medium uppercase tracking-wide text-slate-400">Product</span>
          {Object.entries(PRODUCT_TYPE_LABELS).map(([k, v]) => (
            <Toggle key={k} on={productTypes.includes(k)} onClick={() => toggle('productType', k)}>{v}</Toggle>
          ))}
        </div>
        <div className="flex flex-wrap items-center gap-2" role="group" aria-label="Approved for data">
          <span className="mr-1 text-xs font-medium uppercase tracking-wide text-slate-400">Data</span>
          {Object.entries(CLASSIFICATION_LABELS).map(([k, v]) => (
            <Toggle key={k} on={data.includes(k)} onClick={() => toggle('data', k)}>{v}</Toggle>
          ))}
          <span className="ml-3 mr-1 text-xs font-medium uppercase tracking-wide text-slate-400">AI</span>
          <Toggle on={usesAi === 'true'} onClick={() => setAi('true')}>Uses AI</Toggle>
          <Toggle on={usesAi === 'false'} onClick={() => setAi('false')}>No AI</Toggle>
        </div>
      </div>

      <ErrorNotice error={error} />
      {!items && !error && <Spinner />}
      {items?.length === 0 && (
        <EmptyState title="No approved solutions match">Try fewer filters, or submit a request for review.</EmptyState>
      )}
      <ul className="grid gap-4 md:grid-cols-2">
        {items?.map((s) => (
          <li key={s.id} className="card flex flex-col gap-3 p-5">
            <div className="flex items-start justify-between gap-3">
              <div>
                <Link to={`/solutions/${s.id}`} className="font-semibold text-indigo-700 hover:underline">{s.title}</Link>
                <p className="text-sm text-slate-500">{s.vendor}</p>
              </div>
              <RiskBadge level={s.riskLevel} />
            </div>
            <p className="line-clamp-2 text-sm text-slate-700">{s.purpose}</p>
            <div className="flex flex-wrap gap-1.5 text-xs">
              {s.productType && <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 font-medium text-indigo-700">{PRODUCT_TYPE_LABELS[s.productType]}</span>}
              {s.applicationType && <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-medium text-slate-700">{APPLICATION_TYPE_LABELS[s.applicationType]}</span>}
              <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-medium text-slate-700">
                Up to {CLASSIFICATION_LABELS[s.dataClassification]} data
              </span>
              {s.usesAi && <span className="rounded-full bg-amber-50 px-2.5 py-0.5 font-medium text-amber-800">Uses AI</span>}
            </div>
            <div className="mt-auto flex items-end justify-between gap-3 text-xs text-slate-500">
              <Tags values={s.userTypes} labels={USER_TYPE_LABELS} />
              <span className="shrink-0">Approved {formatDate(s.approvedAt)}</span>
            </div>
          </li>
        ))}
      </ul>
    </>
  );
}
