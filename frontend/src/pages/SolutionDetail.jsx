import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { RiskBadge } from '../components/Badges';
import { Tags } from '../components/IntakeView';
import { ErrorNotice, Spinner } from '../components/ui';
import { api } from '../lib/api';
import { AUTH_LABELS, CLASSIFICATION_LABELS, HOSTING_LABELS, formatDate } from '../lib/format';
import {
  ACCESS_METHOD_LABELS,
  AI_DATA_USE_LABELS,
  AI_MODEL_TYPE_LABELS,
  APPLICATION_TYPE_LABELS,
  DATA_TYPE_LABELS,
  MAINTAINER_LABELS,
  PRODUCT_TYPE_LABELS,
  USER_TYPE_LABELS,
} from '../lib/intake';

function Fact({ label, children }) {
  return (
    <div>
      <dt className="text-xs font-medium uppercase tracking-wide text-slate-400">{label}</dt>
      <dd className="mt-1 text-sm text-slate-800">{children || '—'}</dd>
    </div>
  );
}

function Text({ label, value }) {
  if (!value) return null;
  return (
    <div>
      <h2 className="text-xs font-medium uppercase tracking-wide text-slate-400">{label}</h2>
      <p className="mt-1 whitespace-pre-wrap text-sm text-slate-800">{value}</p>
    </div>
  );
}

export default function SolutionDetail() {
  const { id } = useParams();
  const [solution, setSolution] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    api.getSolution(id).then(setSolution).catch(setError);
  }, [id]);

  if (error) {
    return (
      <div className="space-y-4">
        <ErrorNotice error={error} />
        <Link className="text-sm text-indigo-600 hover:underline" to="/solutions">Back to approved solutions</Link>
      </div>
    );
  }
  if (!solution) return <Spinner />;
  const s = solution.summary;

  return (
    <>
      <Link to="/solutions" className="text-sm text-slate-500 hover:text-slate-700">← Approved solutions</Link>
      <div className="mb-6 mt-3">
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-semibold tracking-tight">{s.title}</h1>
          <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700 ring-1 ring-inset ring-emerald-600/20">Approved</span>
          <RiskBadge level={s.riskLevel} />
        </div>
        <p className="mt-1 text-sm text-slate-500">
          {s.vendor} · approved {formatDate(s.approvedAt)}{solution.approvedBy && <> by {solution.approvedBy}</>} · requested by {solution.requestedBy}
        </p>
      </div>

      {solution.approvalNote && (
        <div className="mb-6 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-900">
          <p className="font-semibold">Conditions of approval</p>
          <p className="mt-1 whitespace-pre-wrap">{solution.approvalNote}</p>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-[1fr_20rem]">
        <section className="card space-y-5 p-5">
          <Text label="Business problem" value={s.purpose} />
          <Text label="Requirements" value={solution.requirements} />
          <Text label="How it meets them" value={solution.requirementsFit} />
          <Text label="Assumptions" value={solution.assumptions} />
          <Text label="Technical summary" value={solution.technicalSummary} />
          <Text label="Integrations" value={solution.integrations} />
        </section>
        <aside className="space-y-6">
          <section className="card p-5">
            <dl className="space-y-4">
              <Fact label="Product type">{PRODUCT_TYPE_LABELS[s.productType]}</Fact>
              <Fact label="Application type">{APPLICATION_TYPE_LABELS[s.applicationType]}</Fact>
              <Fact label="Hosting">{[HOSTING_LABELS[s.hostingModel], solution.hostingLocation].filter(Boolean).join(' · ')}</Fact>
              <Fact label="Maintained by">{MAINTAINER_LABELS[solution.maintainedBy]}</Fact>
              <Fact label="Sign-in">{AUTH_LABELS[solution.authModel]}</Fact>
              <Fact label="Approved for data up to">{CLASSIFICATION_LABELS[s.dataClassification]}</Fact>
              <Fact label="Data"><Tags values={s.dataTypes} labels={DATA_TYPE_LABELS} tone="indigo" /></Fact>
              <Fact label="Users"><Tags values={s.userTypes} labels={USER_TYPE_LABELS} /></Fact>
              <Fact label="Access"><Tags values={s.accessMethods} labels={ACCESS_METHOD_LABELS} /></Fact>
            </dl>
          </section>
          <section className="card p-5">
            <h2 className="mb-3 font-semibold">AI</h2>
            {s.usesAi === true && solution.ai ? (
              <dl className="space-y-4">
                <Fact label="Model or service">{solution.ai.model}</Fact>
                <Fact label="Type"><Tags values={solution.ai.modelTypes} labels={AI_MODEL_TYPE_LABELS} /></Fact>
                <Fact label="Data use">{AI_DATA_USE_LABELS[solution.ai.dataUse]}</Fact>
              </dl>
            ) : (
              <p className="text-sm text-slate-600">{s.usesAi === false ? "Doesn't use AI." : 'Not recorded.'}</p>
            )}
          </section>
        </aside>
      </div>
    </>
  );
}
