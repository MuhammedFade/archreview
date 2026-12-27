import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { RiskBadge, StatusBadge } from '../components/Badges';
import IntakeView from '../components/IntakeView';
import { DIAGRAM_ACCEPT, isAllowedDiagram } from '../lib/intake';
import ReviewPanel from '../components/ReviewPanel';
import { ErrorNotice, Modal, Spinner, Toast } from '../components/ui';
import { api, saveBlob } from '../lib/api';
import { useAuth } from '../lib/auth';
import {
  AUDIT_LABELS,
  AUTH_LABELS,
  CLASSIFICATION_LABELS,
  HOSTING_LABELS,
  formatBytes,
  formatDate,
  formatDateTime,
  timeAgo,
} from '../lib/format';
import { useRequestEvents } from '../lib/realtime';

const ACTIONS = {
  SUBMIT: { label: 'Submit for review', style: 'btn-primary' },
  START_REVIEW: { label: 'Start review', style: 'btn-primary' },
  REQUEST_CHANGES: {
    label: 'Request changes',
    style: 'btn-warning',
    note: { required: true, prompt: 'What does the submitter need to change or add?' },
  },
  APPROVE: { label: 'Approve', style: 'btn-success', note: { required: false, prompt: 'Any conditions or follow-ups? (optional)' } },
  REJECT: { label: 'Reject', style: 'btn-danger', note: { required: true, prompt: 'Why is this being rejected?' } },
};

function Fact({ label, children }) {
  return (
    <div>
      <dt className="text-xs font-medium uppercase tracking-wide text-slate-400">{label}</dt>
      <dd className="mt-1 text-sm text-slate-800">{children || '—'}</dd>
    </div>
  );
}

function NoteDialog({ action, onCancel, onConfirm }) {
  const config = ACTIONS[action];
  const [note, setNote] = useState('');
  return (
    <Modal title={config.label} onClose={onCancel}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          onConfirm(note);
        }}
      >
        <label className="label" htmlFor="note">{config.note.prompt}</label>
        <textarea id="note" className="input min-h-28" autoFocus required={config.note.required} value={note}
          onChange={(e) => setNote(e.target.value)} />
        <div className="mt-4 flex justify-end gap-2">
          <button type="button" className="btn-secondary" onClick={onCancel}>Cancel</button>
          <button type="submit" className={config.style}>{config.label}</button>
        </div>
      </form>
    </Modal>
  );
}

function Attachments({ request, onChanged, setError }) {
  const { user, isAdmin } = useAuth();
  const input = useRef(null);
  const [busy, setBusy] = useState(false);

  async function upload(e) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!isAllowedDiagram(file.name)) {
      setError({ message: `${file.name} can't be attached. Attach the diagram as a PDF, PNG or JPG file.` });
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      setError({ message: 'Files can be at most 10 MB.' });
      return;
    }
    setBusy(true);
    try {
      await api.uploadAttachment(request.id, file);
      await onChanged();
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card p-5">
      <div className="mb-3 flex items-center justify-between">
        <div>
          <h2 className="font-semibold">Architecture diagrams</h2>
          <p className="text-xs text-slate-500">PDF, PNG or JPG, up to 10 MB</p>
        </div>
        {request.permissions.canAttach && (
          <>
            <input ref={input} type="file" className="hidden" aria-label="Upload file" onChange={upload}
              accept={DIAGRAM_ACCEPT} />
            <button type="button" className="btn-secondary !py-1.5 text-xs" disabled={busy} onClick={() => input.current.click()}>
              {busy ? 'Uploading…' : 'Add diagram'}
            </button>
          </>
        )}
      </div>
      {request.attachments.length === 0 ? (
        <p className="text-sm text-slate-500">
          No files yet. Attach the architecture diagram showing every component, how they connect, and the protocol and
          port on each connection, as a PDF, PNG or JPG.
        </p>
      ) : (
        <ul className="divide-y divide-slate-100">
          {request.attachments.map((a) => (
            <li key={a.id} className="flex items-center justify-between gap-3 py-2 text-sm">
              <button type="button" className="truncate text-left text-indigo-700 hover:underline"
                onClick={async () => saveBlob(await api.downloadAttachment(request.id, a.id), a.filename)}>
                {a.filename}
              </button>
              <span className="flex shrink-0 items-center gap-3 text-xs text-slate-500">
                {formatBytes(a.sizeBytes)} · {a.uploadedBy}
                {!['APPROVED', 'REJECTED'].includes(request.status) && (a.uploadedBy === user.displayName || isAdmin) && (
                  <button type="button" className="text-rose-600 hover:underline"
                    onClick={async () => {
                      try {
                        await api.deleteAttachment(request.id, a.id);
                        await onChanged();
                      } catch (err) {
                        setError(err);
                      }
                    }}>
                    Remove
                  </button>
                )}
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

function Discussion({ request, onChanged }) {
  const [body, setBody] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  return (
    <section className="card p-5">
      <h2 className="mb-4 font-semibold">Discussion</h2>
      {request.comments.length === 0 && <p className="mb-4 text-sm text-slate-500">No comments yet.</p>}
      <ul className="space-y-4">
        {request.comments.map((c) => (
          <li key={c.id} className="flex gap-3">
            <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-indigo-100 text-xs font-semibold text-indigo-700">
              {c.author.displayName.split(' ').map((p) => p[0]).join('').slice(0, 2)}
            </span>
            <div>
              <p className="text-sm">
                <span className="font-medium">{c.author.displayName}</span>
                <span className="ml-2 text-xs text-slate-400">{timeAgo(c.createdAt)}</span>
              </p>
              <p className="mt-0.5 whitespace-pre-wrap text-sm text-slate-700">{c.body}</p>
            </div>
          </li>
        ))}
      </ul>
      <form
        className="mt-5 space-y-2"
        onSubmit={async (e) => {
          e.preventDefault();
          setBusy(true);
          setError(null);
          try {
            await api.comment(request.id, body);
            setBody('');
            await onChanged();
          } catch (err) {
            setError(err);
          } finally {
            setBusy(false);
          }
        }}
      >
        <ErrorNotice error={error} />
        <textarea className="input min-h-20" placeholder="Ask a question or add context" aria-label="Comment"
          value={body} onChange={(e) => setBody(e.target.value)} required maxLength={5000} />
        <div className="flex justify-end">
          <button type="submit" className="btn-secondary" disabled={busy || !body.trim()}>Comment</button>
        </div>
      </form>
    </section>
  );
}

function History({ history }) {
  return (
    <section className="card p-5">
      <h2 className="mb-4 font-semibold">History</h2>
      <ol className="relative space-y-4 border-l border-slate-200 pl-5">
        {[...history].reverse().map((e) => (
          <li key={e.id} className="text-sm">
            <span className="absolute -left-1.5 mt-1.5 h-3 w-3 rounded-full border-2 border-white bg-indigo-400" />
            <p>
              <span className="font-medium">{e.actor.displayName}</span>{' '}
              <span className="text-slate-600">{AUDIT_LABELS[e.action] ?? e.action}</span>
            </p>
            {e.detail && <p className="mt-0.5 text-slate-500">{e.detail}</p>}
            <p className="text-xs text-slate-400">{formatDateTime(e.at)}</p>
          </li>
        ))}
      </ol>
    </section>
  );
}

function AssignReviewer({ request, onAssigned, setError }) {
  const [reviewers, setReviewers] = useState([]);
  useEffect(() => {
    api.reviewers().then(setReviewers).catch(() => setReviewers([]));
  }, []);
  const options = reviewers.filter((r) => r.id !== request.submitter.id);
  return (
    <select
      className="input w-auto !py-1.5 text-sm"
      aria-label="Assign reviewer"
      value=""
      onChange={async (e) => {
        try {
          onAssigned(await api.assign(request.id, Number(e.target.value)));
        } catch (err) {
          setError(err);
        }
      }}
    >
      <option value="" disabled>{request.reviewer ? 'Reassign to…' : 'Assign to…'}</option>
      {options.map((r) => <option key={r.id} value={r.id}>{r.displayName}</option>)}
    </select>
  );
}

export default function RequestDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [request, setRequest] = useState(null);
  const [sheet, setSheet] = useState(null);
  const [tab, setTab] = useState('overview');
  const [error, setError] = useState(null);
  const [loadError, setLoadError] = useState(null);
  const [pendingNote, setPendingNote] = useState(null);
  const [busy, setBusy] = useState(false);
  const [toast, setToast] = useState(null);

  const load = useCallback(
    () =>
      Promise.all([api.getRequest(id), api.reviewSheet(id)])
        .then(([r, s]) => {
          setRequest(r);
          setSheet(s);
        })
        .catch(setLoadError),
    [id],
  );

  useEffect(() => {
    load();
  }, [load]);

  useRequestEvents((event) => {
    if (String(event.requestId) !== String(id) || event.actorId === user.id) return;
    load();
    setToast(`${event.actorName} just updated this request`);
  });

  const clearToast = useCallback(() => setToast(null), []);

  if (loadError) {
    return (
      <div className="space-y-4">
        <ErrorNotice error={loadError} />
        <Link className="text-sm text-indigo-600 hover:underline" to="/requests">Back to requests</Link>
      </div>
    );
  }
  if (!request || !sheet) return <Spinner />;

  async function run(action, note) {
    setBusy(true);
    setError(null);
    try {
      const updated = await api.transition(request.id, action, note || null);
      setRequest(updated);
      setSheet(await api.reviewSheet(request.id));
      if (action === 'START_REVIEW') setTab('review');
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
      setPendingNote(null);
    }
  }

  const tabs = [
    ['overview', 'Overview'],
    ['review', `Review checklist (${sheet.assessedCount}/${sheet.totalCount})`],
    ['discussion', `Discussion (${request.comments.length})`],
    ['history', 'History'],
  ];

  return (
    <>
      <Link to="/requests" className="text-sm text-slate-500 hover:text-slate-700">← All requests</Link>
      <div className="mb-6 mt-3 flex flex-wrap items-start justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-3">
            <h1 className="text-2xl font-semibold tracking-tight">{request.title}</h1>
            <StatusBadge status={request.status} />
            <RiskBadge level={request.riskLevel} score={request.riskScore} />
          </div>
          <p className="mt-1 text-sm text-slate-500">
            {request.vendor} · submitted by {request.submitter.displayName}
            {request.reviewer && <> · reviewer {request.reviewer.displayName}</>}
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {request.permissions.canAssign && (
            <AssignReviewer request={request} setError={setError} onAssigned={(r) => { setRequest(r); load(); }} />
          )}
          {request.permissions.canEdit && <Link className="btn-secondary" to={`/requests/${request.id}/edit`}>Edit</Link>}
          {request.permissions.canDelete && (
            <button type="button" className="btn-ghost text-rose-600" disabled={busy}
              onClick={async () => {
                if (!window.confirm('Delete this draft? This cannot be undone.')) return;
                try {
                  await api.deleteRequest(request.id);
                  navigate('/requests');
                } catch (err) {
                  setError(err);
                }
              }}>
              Delete draft
            </button>
          )}
          {request.allowedActions.map((a) => (
            <button key={a} type="button" className={ACTIONS[a].style} disabled={busy}
              onClick={() => (ACTIONS[a].note ? setPendingNote(a) : run(a))}>
              {ACTIONS[a].label}
            </button>
          ))}
        </div>
      </div>

      <div className="mb-4"><ErrorNotice error={error} onDismiss={() => setError(null)} /></div>

      {request.decisionNote && (
        <div className={`mb-6 rounded-xl border p-4 text-sm ${
          request.status === 'REJECTED' ? 'border-rose-200 bg-rose-50 text-rose-900'
            : request.status === 'APPROVED' ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
              : 'border-amber-200 bg-amber-50 text-amber-900'}`}>
          <p className="font-semibold">
            {request.status === 'CHANGES_REQUESTED' ? 'Changes requested' : request.status === 'APPROVED' ? 'Approval note' : 'Reviewer note'}
            {request.reviewer && <span className="font-normal"> from {request.reviewer.displayName}</span>}
          </p>
          <p className="mt-1 whitespace-pre-wrap">{request.decisionNote}</p>
        </div>
      )}

      <div className="mb-6 flex gap-1 overflow-x-auto border-b border-slate-200" role="tablist">
        {tabs.map(([key, label]) => (
          <button key={key} type="button" role="tab" aria-selected={tab === key} onClick={() => setTab(key)}
            className={`whitespace-nowrap border-b-2 px-4 py-2 text-sm font-medium transition ${
              tab === key ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}>
            {label}
          </button>
        ))}
      </div>

      {tab === 'overview' && (
        <div className="grid gap-6 lg:grid-cols-[1fr_20rem]">
          <div className="min-w-0 space-y-6">
            {request.permissions.canEdit && request.intakeMissing.length > 0 && (
              <div className="rounded-xl border border-sky-200 bg-sky-50 p-4 text-sm text-sky-900" data-testid="intake-missing">
                <p className="font-semibold">Before you can submit</p>
                <ul className="mt-1 list-disc pl-5">
                  {request.intakeMissing.map((m) => <li key={m}>{m}</li>)}
                </ul>
                <Link className="mt-2 inline-block font-medium text-sky-800 underline" to={`/requests/${request.id}/edit`}>
                  Continue the form
                </Link>
              </div>
            )}
            <section className="card space-y-5 p-5">
              <div>
                <h2 className="text-xs font-medium uppercase tracking-wide text-slate-400">Business problem</h2>
                <p className="mt-1 whitespace-pre-wrap text-sm text-slate-800">{request.purpose}</p>
              </div>
              <dl className="grid gap-5 sm:grid-cols-3">
                <Fact label="Data">{CLASSIFICATION_LABELS[request.dataClassification]}</Fact>
                <Fact label="Hosting">{HOSTING_LABELS[request.hostingModel]}</Fact>
                <Fact label="Sign-in">{AUTH_LABELS[request.authModel]}</Fact>
                <Fact label="Expected users">{request.expectedUsers?.toLocaleString()}</Fact>
                <Fact label="Created">{formatDate(request.createdAt)}</Fact>
                <Fact label="Submitted">{formatDate(request.submittedAt)}</Fact>
              </dl>
              <div>
                <h2 className="text-xs font-medium uppercase tracking-wide text-slate-400">Integrations</h2>
                <p className="mt-1 whitespace-pre-wrap text-sm text-slate-800">{request.integrations || '—'}</p>
              </div>
            </section>
            {request.intake ? (
              <IntakeView intake={request.intake} />
            ) : (
              <p className="rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-600">
                This request was submitted before the full review intake existed, so it only has the details above.
              </p>
            )}
          </div>
          <Attachments request={request} onChanged={load} setError={setError} />
        </div>
      )}
      {tab === 'review' && (
        <ReviewPanel requestId={request.id} sheet={sheet}
          onChange={(s) => {
            setSheet(s);
            setRequest((r) => ({ ...r, riskScore: s.assessedCount ? s.riskScore : null, riskLevel: s.assessedCount ? s.riskLevel : null }));
          }} />
      )}
      {tab === 'discussion' && <Discussion request={request} onChanged={load} />}
      {tab === 'history' && <History history={request.history} />}

      {pendingNote && <NoteDialog action={pendingNote} onCancel={() => setPendingNote(null)} onConfirm={(note) => run(pendingNote, note)} />}
      <Toast message={toast} onClose={clearToast} />
    </>
  );
}
