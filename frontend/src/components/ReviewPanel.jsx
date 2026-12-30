import { useState } from 'react';
import { RiskBadge } from './Badges';
import { ErrorNotice } from './ui';
import { api } from '../lib/api';
import { CATEGORY_LABELS, RISK_BAR } from '../lib/format';

const RESULTS = [
  { value: 'PASS', label: 'Pass', on: 'bg-emerald-600 text-white ring-emerald-600' },
  { value: 'GAP', label: 'Gap', on: 'bg-rose-600 text-white ring-rose-600' },
  { value: 'NOT_APPLICABLE', label: 'N/A', on: 'bg-stone-600 text-white ring-stone-600' },
];

const RESULT_TEXT = { PASS: 'Pass', GAP: 'Gap', NOT_APPLICABLE: 'Not applicable' };

function ItemRow({ row, canAssess, onSave }) {
  const [comment, setComment] = useState(row.comment ?? '');
  const [busy, setBusy] = useState(false);
  const item = row.item;

  async function save(result) {
    setBusy(true);
    try {
      await onSave(item.id, result, comment);
    } finally {
      setBusy(false);
    }
  }

  return (
    <li className="py-4" data-testid={`item-${item.code}`}>
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0 flex-1">
          <p className="text-sm text-stone-900">
            <span className="mr-2 font-mono text-xs text-stone-500">{item.code}</span>
            {item.question}
          </p>
          <p className="mt-1 flex flex-wrap gap-2 text-xs text-stone-500">
            <span>Weight {item.weight}</span>
            {item.critical && <span className="font-medium text-rose-700">Critical: a gap blocks approval</span>}
          </p>
          {item.guidance && <p className="mt-1 text-xs text-stone-500">{item.guidance}</p>}
        </div>
        {canAssess ? (
          <div className="flex shrink-0 gap-1" role="group" aria-label={`Result for ${item.code}`}>
            {RESULTS.map((r) => (
              <button
                key={r.value}
                type="button"
                disabled={busy}
                aria-pressed={row.result === r.value}
                onClick={() => save(r.value)}
                className={`rounded-md px-2.5 py-1 text-xs font-medium ring-1 ring-inset transition ${
                  row.result === r.value ? r.on : 'bg-white text-stone-600 ring-stone-300 hover:bg-stone-50'
                }`}
              >
                {r.label}
              </button>
            ))}
          </div>
        ) : (
          <span
            className={`shrink-0 rounded-md px-2 py-1 text-xs font-medium ${
              row.result === 'GAP' ? 'bg-rose-50 text-rose-700'
                : row.result === 'PASS' ? 'bg-emerald-50 text-emerald-700'
                  : 'bg-stone-100 text-stone-500'
            }`}
          >
            {row.result ? RESULT_TEXT[row.result] : 'Not assessed'}
          </span>
        )}
      </div>
      {canAssess ? (
        <input
          className="input mt-2 !py-1.5 text-xs"
          placeholder="Reviewer note (saved with the result)"
          aria-label={`Note for ${item.code}`}
          value={comment}
          onChange={(e) => setComment(e.target.value)}
          onBlur={() => row.result && comment !== (row.comment ?? '') && save(row.result)}
        />
      ) : (
        row.comment && <p className="mt-2 rounded-md bg-stone-50 px-3 py-2 text-xs text-stone-600">{row.comment}</p>
      )}
    </li>
  );
}

export default function ReviewPanel({ requestId, sheet, onChange }) {
  const [error, setError] = useState(null);

  async function save(itemId, result, comment) {
    setError(null);
    try {
      onChange(await api.recordFinding(requestId, itemId, result, comment));
    } catch (err) {
      setError(err);
    }
  }

  const byCategory = sheet.items.reduce((acc, row) => {
    (acc[row.item.category] ??= []).push(row);
    return acc;
  }, {});
  const pct = sheet.totalCount ? Math.round((sheet.assessedCount / sheet.totalCount) * 100) : 0;

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_18rem]">
      <div className="space-y-4">
        <ErrorNotice error={error} onDismiss={() => setError(null)} />
        {Object.entries(byCategory).map(([category, rows]) => (
          <section key={category} className="card px-5">
            <h3 className="border-b border-stone-100 py-3 text-sm font-semibold">{CATEGORY_LABELS[category]}</h3>
            <ul className="divide-y divide-stone-100">
              {rows.map((row) => (
                <ItemRow key={row.item.id} row={row} canAssess={sheet.canAssess} onSave={save} />
              ))}
            </ul>
          </section>
        ))}
      </div>

      <aside className="space-y-4 lg:sticky lg:top-6 lg:self-start">
        <div className="card p-5">
          <p className="text-sm text-stone-500">Risk score</p>
          <div className="mt-1 flex items-baseline gap-3">
            <span className="font-mono text-4xl font-medium tabular-nums" data-testid="risk-score">{sheet.riskScore}</span>
            <RiskBadge level={sheet.riskLevel} />
          </div>
          <div className="mt-3 h-1.5 rounded-sm bg-stone-100">
            <div className={`h-1.5 rounded-sm ${RISK_BAR[sheet.riskLevel]}`} style={{ width: `${sheet.riskScore}%` }} />
          </div>
          <p className="mt-3 text-xs text-stone-500">
            Weighted share of gaps, scaled by data sensitivity. A critical gap makes it at least High.
          </p>
        </div>
        <div className="card p-5">
          <div className="flex justify-between text-sm">
            <span className="text-stone-500">Assessed</span>
            <span className="font-medium tabular-nums">{sheet.assessedCount} of {sheet.totalCount}</span>
          </div>
          <div className="mt-2 h-1.5 rounded-sm bg-stone-100">
            <div className="h-1.5 rounded-sm bg-brand-500" style={{ width: `${pct}%` }} />
          </div>
          <ul className="mt-4 space-y-1.5 text-xs">
            {sheet.categories.map((c) => (
              <li key={c.category} className="flex justify-between">
                <span className="text-stone-600">{CATEGORY_LABELS[c.category]}</span>
                <span className="tabular-nums text-stone-500">
                  {c.assessed}/{c.total}
                  {c.gaps > 0 && <span className="ml-2 font-medium text-rose-600">{c.gaps} gap{c.gaps > 1 ? 's' : ''}</span>}
                </span>
              </li>
            ))}
          </ul>
        </div>
        {sheet.approvalBlockers.length > 0 ? (
          <div className="rounded-md border border-amber-200 bg-amber-50 p-4 text-xs text-amber-900">
            <p className="mb-1 font-semibold">Before this can be approved</p>
            <ul className="list-disc space-y-1 pl-4">
              {sheet.approvalBlockers.map((b) => <li key={b}>{b}</li>)}
            </ul>
          </div>
        ) : (
          <div className="rounded-md border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-900">
            Every item is assessed and there are no critical gaps. This request can be approved.
          </div>
        )}
      </aside>
    </div>
  );
}
