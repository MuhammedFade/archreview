import { RISK_LABELS, RISK_STYLES, STATUS_LABELS, STATUS_STYLES } from '../lib/format';

const base = 'inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset whitespace-nowrap';

export function StatusBadge({ status }) {
  return <span className={`${base} ${STATUS_STYLES[status] ?? ''}`}>{STATUS_LABELS[status] ?? status}</span>;
}

export function RiskBadge({ level, score }) {
  if (!level) return <span className="text-xs text-slate-400">Not scored</span>;
  return (
    <span className={`${base} ${RISK_STYLES[level]}`} title={`Risk score ${score} of 100`}>
      {RISK_LABELS[level]}
      {score !== undefined && score !== null && <span className="opacity-70">· {score}</span>}
    </span>
  );
}
