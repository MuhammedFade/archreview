import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { RiskBadge, StatusBadge } from '../components/Badges';
import { EmptyState, ErrorNotice, PageHeader, Spinner } from '../components/ui';
import { api } from '../lib/api';
import { useAuth } from '../lib/auth';
import { RISK_LABELS, STATUS_LABELS, timeAgo } from '../lib/format';
import { useRequestEvents } from '../lib/realtime';

const SORTS = {
  'updatedAt:desc': 'Recently updated',
  'submittedAt:desc': 'Recently submitted',
  'riskScore:desc': 'Highest risk',
  'title:asc': 'Title A to Z',
};

function Chip({ active, onClick, children }) {
  return (
    <button
      type="button"
      aria-pressed={active}
      onClick={onClick}
      className={`rounded-full px-3 py-1 text-xs font-medium ring-1 ring-inset transition ${
        active ? 'bg-indigo-600 text-white ring-indigo-600' : 'bg-white text-slate-600 ring-slate-300 hover:bg-slate-50'
      }`}
    >
      {children}
    </button>
  );
}

export default function RequestList() {
  const { isStaff } = useAuth();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [search, setSearch] = useState(params.get('q') ?? '');

  const statuses = params.getAll('status');
  const risks = params.getAll('risk');
  const assignedToMe = params.get('assignedToMe') === 'true';
  const sortKey = params.get('sort') ?? 'updatedAt:desc';
  const page = Number(params.get('page') ?? 0);
  const q = params.get('q') ?? '';

  const update = useCallback(
    (changes) => {
      const next = new URLSearchParams(params);
      Object.entries(changes).forEach(([key, value]) => {
        next.delete(key);
        if (Array.isArray(value)) value.forEach((v) => next.append(key, v));
        else if (value !== undefined && value !== null && value !== '' && value !== false) next.set(key, value);
      });
      if (!('page' in changes)) next.delete('page');
      setParams(next, { replace: true });
    },
    [params, setParams],
  );

  // Debounce the search box into the URL.
  useEffect(() => {
    if (search === q) return undefined;
    const t = setTimeout(() => update({ q: search }), 300);
    return () => clearTimeout(t);
  }, [search, q, update]);

  const queryKey = params.toString();
  const load = useCallback(() => {
    const [sort, dir] = sortKey.split(':');
    return api
      .listRequests({ status: statuses, risk: risks, q, assignedToMe, sort, dir, page, size: 15 })
      .then((r) => {
        setResult(r);
        setError(null);
      })
      .catch(setError);
    // queryKey captures every filter
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [queryKey]);

  useEffect(() => {
    load();
  }, [load]);
  useRequestEvents(load);

  const toggle = (list, value) => (list.includes(value) ? list.filter((v) => v !== value) : [...list, value]);
  const filtered = statuses.length || risks.length || q || assignedToMe;

  return (
    <>
      <PageHeader
        title="Requests"
        subtitle={isStaff ? 'All review requests' : (
          <>Requests you have submitted. Other people's requests stay private; see what's already approved in{' '}
            <Link className="text-indigo-600 hover:underline" to="/solutions">Approved solutions</Link>.</>
        )}
        actions={<Link className="btn-primary" to="/requests/new">New request</Link>}
      />

      <div className="card mb-4 space-y-3 p-4">
        <div className="flex flex-wrap items-center gap-3">
          <input
            className="input max-w-sm"
            type="search"
            placeholder="Search title, vendor or purpose"
            aria-label="Search requests"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <select className="input w-auto" aria-label="Sort" value={sortKey} onChange={(e) => update({ sort: e.target.value })}>
            {Object.entries(SORTS).map(([key, label]) => (
              <option key={key} value={key}>{label}</option>
            ))}
          </select>
          {isStaff && (
            <label className="flex items-center gap-2 text-sm text-slate-600">
              <input type="checkbox" className="rounded border-slate-300" checked={assignedToMe}
                onChange={(e) => update({ assignedToMe: e.target.checked })} />
              Assigned to me
            </label>
          )}
          {filtered && (
            <button type="button" className="btn-ghost !py-1 text-xs" onClick={() => { setSearch(''); setParams({}); }}>
              Clear filters
            </button>
          )}
        </div>
        <div className="flex flex-wrap gap-2" role="group" aria-label="Filter by status">
          {Object.entries(STATUS_LABELS).map(([s, label]) => (
            <Chip key={s} active={statuses.includes(s)} onClick={() => update({ status: toggle(statuses, s) })}>{label}</Chip>
          ))}
          <span className="mx-1 w-px bg-slate-200" />
          {Object.entries(RISK_LABELS).map(([r, label]) => (
            <Chip key={r} active={risks.includes(r)} onClick={() => update({ risk: toggle(risks, r) })}>{label} risk</Chip>
          ))}
        </div>
      </div>

      <ErrorNotice error={error} />
      {!result && !error && <Spinner />}
      {result && result.items.length === 0 && (
        <EmptyState title={filtered ? 'No requests match these filters' : 'No requests yet'}>
          {!filtered && <Link className="text-indigo-600 hover:underline" to="/requests/new">Submit the first one</Link>}
        </EmptyState>
      )}
      {result && result.items.length > 0 && (
        <div className="card overflow-hidden">
          <table className="min-w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-4 py-3">Request</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Risk</th>
                <th className="hidden px-4 py-3 md:table-cell">{isStaff ? 'Submitter' : 'Reviewer'}</th>
                <th className="hidden px-4 py-3 text-right md:table-cell">Updated</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {result.items.map((r) => (
                <tr key={r.id} className="cursor-pointer hover:bg-slate-50" onClick={() => navigate(`/requests/${r.id}`)}>
                  <td className="px-4 py-3">
                    <Link to={`/requests/${r.id}`} className="font-medium text-slate-900 hover:text-indigo-700"
                      onClick={(e) => e.stopPropagation()}>
                      {r.title}
                    </Link>
                    <p className="text-xs text-slate-500">{r.vendor}</p>
                  </td>
                  <td className="px-4 py-3"><StatusBadge status={r.status} /></td>
                  <td className="px-4 py-3"><RiskBadge level={r.riskLevel} score={r.riskScore} /></td>
                  <td className="hidden px-4 py-3 text-slate-600 md:table-cell">
                    {isStaff ? r.submitter.displayName : r.reviewer?.displayName ?? '—'}
                  </td>
                  <td className="hidden px-4 py-3 text-right text-xs text-slate-500 md:table-cell">{timeAgo(r.updatedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          {result.totalPages > 1 && (
            <div className="flex items-center justify-between border-t border-slate-200 px-4 py-3 text-sm">
              <span className="text-slate-500">
                Page {result.page + 1} of {result.totalPages} · {result.totalItems} requests
              </span>
              <div className="flex gap-2">
                <button type="button" className="btn-secondary !py-1" disabled={page === 0}
                  onClick={() => update({ page: page - 1 })}>Previous</button>
                <button type="button" className="btn-secondary !py-1" disabled={page + 1 >= result.totalPages}
                  onClick={() => update({ page: page + 1 })}>Next</button>
              </div>
            </div>
          )}
        </div>
      )}
    </>
  );
}
