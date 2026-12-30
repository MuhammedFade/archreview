import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { ErrorNotice, PageHeader, Spinner } from '../components/ui';
import { api } from '../lib/api';
import { useAuth } from '../lib/auth';
import {
  AUDIT_LABELS,
  CATEGORY_LABELS,
  RISK_BAR,
  RISK_LABELS,
  STATUS_LABELS,
  timeAgo,
} from '../lib/format';
import { useRequestEvents } from '../lib/realtime';

const STATUS_BAR = {
  DRAFT: 'bg-stone-400',
  SUBMITTED: 'bg-sky-700',
  IN_REVIEW: 'bg-brand-600',
  CHANGES_REQUESTED: 'bg-amber-500',
  APPROVED: 'bg-emerald-700',
  REJECTED: 'bg-rose-700',
};

function Stat({ label, value, hint, to }) {
  const body = (
    <div className="group h-full px-5 py-4">
      <p className="text-sm text-stone-600 group-hover:text-brand-700">{label}</p>
      <p className="mt-1 font-mono text-3xl font-medium tabular-nums text-stone-900">{value}</p>
      {hint && <p className="mt-1 text-xs text-stone-500">{hint}</p>}
    </div>
  );
  return to ? <Link to={to}>{body}</Link> : body;
}

function Bars({ data, labels, colors, linkFor }) {
  const max = Math.max(1, ...Object.values(data));
  return (
    <ul className="space-y-3">
      {Object.entries(data).map(([key, count]) => (
        <li key={key}>
          <Link to={linkFor(key)} className="group block">
            <div className="mb-1 flex justify-between text-sm">
              <span className="text-stone-600 group-hover:text-brand-700">{labels[key]}</span>
              <span className="font-medium tabular-nums">{count}</span>
            </div>
            <div className="h-1.5 rounded-sm bg-stone-100">
              <div className={`h-1.5 rounded-sm ${colors[key]}`} style={{ width: `${(count / max) * 100}%` }} />
            </div>
          </Link>
        </li>
      ))}
    </ul>
  );
}

export default function Dashboard() {
  const { user, isStaff } = useAuth();
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);

  const load = useCallback(() => api.dashboard().then(setData).catch(setError), []);
  useEffect(() => {
    load();
  }, [load]);
  useRequestEvents(load);

  if (error) return <ErrorNotice error={error} />;
  if (!data) return <Spinner />;

  const open = data.byStatus.SUBMITTED + data.byStatus.IN_REVIEW + data.byStatus.CHANGES_REQUESTED;
  return (
    <>
      <PageHeader
        title={`Welcome back, ${user.displayName.split(' ')[0]}`}
        subtitle={isStaff ? 'Every review across the team' : 'Your requests and where they stand'}
        actions={<Link className="btn-primary" to="/requests/new">New request</Link>}
      />

      <div className="card grid sm:grid-cols-2 lg:grid-cols-4 [&>*]:border-stone-200 [&>*+*]:border-t lg:[&>*+*]:border-l lg:[&>*+*]:border-t-0">
        <Stat label="Total requests" value={data.total} to="/requests" />
        <Stat label="Open" value={open} hint="Submitted, in review or with changes requested"
          to="/requests?status=SUBMITTED&status=IN_REVIEW&status=CHANGES_REQUESTED" />
        {isStaff ? (
          <Stat label="Assigned to me" value={data.assignedToMe} hint={`${data.awaitingReview} waiting for a reviewer`}
            to="/requests?assignedToMe=true" />
        ) : (
          <Stat label="Waiting for a reviewer" value={data.awaitingReview} to="/requests?status=SUBMITTED" />
        )}
        <Stat label="Average time to decision"
          value={data.averageDaysToDecision === null ? '—' : `${data.averageDaysToDecision} d`}
          hint="From submission to approval or rejection" />
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-3">
        <section className="card p-5">
          <h2 className="mb-4 font-semibold">By status</h2>
          <Bars data={data.byStatus} labels={STATUS_LABELS} colors={STATUS_BAR} linkFor={(s) => `/requests?status=${s}`} />
        </section>
        <section className="card p-5">
          <h2 className="mb-4 font-semibold">By risk</h2>
          <Bars data={data.byRisk} labels={RISK_LABELS} colors={RISK_BAR} linkFor={(r) => `/requests?risk=${r}`} />
          <p className="mt-4 text-xs text-stone-400">Scored requests that have left draft.</p>
        </section>
        <section className="card p-5">
          <h2 className="mb-4 font-semibold">Most common gaps</h2>
          {data.topGapCategories.length === 0 ? (
            <p className="text-sm text-stone-500">No gaps recorded yet.</p>
          ) : (
            <ol className="space-y-2">
              {data.topGapCategories.map((g, i) => (
                <li key={g.category} className="flex items-center justify-between text-sm">
                  <span className="text-stone-600">
                    <span className="mr-2 text-stone-400">{i + 1}.</span>
                    {CATEGORY_LABELS[g.category]}
                  </span>
                  <span className="rounded-sm bg-rose-50 px-1.5 py-0.5 tabular-nums text-xs font-medium text-rose-700">
                    {g.gaps} {g.gaps === 1 ? 'gap' : 'gaps'}
                  </span>
                </li>
              ))}
            </ol>
          )}
        </section>
      </div>

      <section className="card mt-6 p-5">
        <h2 className="mb-4 font-semibold">Recent activity</h2>
        {data.recentActivity.length === 0 ? (
          <p className="text-sm text-stone-500">Nothing has happened yet.</p>
        ) : (
          <ul className="divide-y divide-stone-100">
            {data.recentActivity.map((e) => (
              <li key={e.id} className="flex items-baseline justify-between gap-4 py-2.5 text-sm">
                <span>
                  <span className="font-medium">{e.actor.displayName}</span>{' '}
                  <span className="text-stone-500">{AUDIT_LABELS[e.action] ?? e.action}</span>{' '}
                  <Link className="text-brand-700 hover:underline" to={`/requests/${e.requestId}`}>{e.requestTitle}</Link>
                  {e.action === 'FINDING_RECORDED' && e.detail && <span className="text-stone-400"> · {e.detail}</span>}
                </span>
                <span className="shrink-0 text-xs text-stone-400">{timeAgo(e.at)}</span>
              </li>
            ))}
          </ul>
        )}
      </section>
    </>
  );
}
