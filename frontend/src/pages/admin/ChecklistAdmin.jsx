import { useCallback, useEffect, useState } from 'react';
import { ErrorNotice, Modal, PageHeader, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { CATEGORY_LABELS } from '../../lib/format';

const BLANK = { code: '', category: 'SECURITY', question: '', guidance: '', weight: 3, critical: false, active: true, sortOrder: 0 };

function ItemDialog({ initial, onClose, onSaved }) {
  const [form, setForm] = useState(initial);
  const [error, setError] = useState(null);
  const set = (key, value) => setForm({ ...form, [key]: value });

  async function save(e) {
    e.preventDefault();
    setError(null);
    const body = { ...form, weight: Number(form.weight), sortOrder: Number(form.sortOrder) };
    try {
      await (form.id ? api.updateChecklistItem(form.id, body) : api.createChecklistItem(body));
      onSaved();
    } catch (err) {
      setError(err);
    }
  }

  return (
    <Modal title={form.id ? `Edit ${initial.code}` : 'New checklist item'} onClose={onClose}>
      <form className="space-y-4" onSubmit={save}>
        <ErrorNotice error={error} />
        <div className="grid grid-cols-2 gap-4">
          <div>
            <label className="label" htmlFor="code">Code</label>
            <input id="code" className="input" required placeholder="SEC-04" value={form.code}
              onChange={(e) => set('code', e.target.value.toUpperCase())} />
            {error?.fields?.code && <p className="mt-1 text-xs text-rose-600">{error.fields.code}</p>}
          </div>
          <div>
            <label className="label" htmlFor="category">Category</label>
            <select id="category" className="input" value={form.category} onChange={(e) => set('category', e.target.value)}>
              {Object.entries(CATEGORY_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </div>
        </div>
        <div>
          <label className="label" htmlFor="question">Question</label>
          <textarea id="question" className="input" required maxLength={500} value={form.question}
            onChange={(e) => set('question', e.target.value)} />
        </div>
        <div>
          <label className="label" htmlFor="guidance">Guidance for reviewers</label>
          <textarea id="guidance" className="input" maxLength={2000} value={form.guidance ?? ''}
            onChange={(e) => set('guidance', e.target.value)} />
        </div>
        <div className="grid grid-cols-2 gap-4">
          <div>
            <label className="label" htmlFor="weight">Weight (1 to 5)</label>
            <input id="weight" className="input" type="number" min={1} max={5} value={form.weight}
              onChange={(e) => set('weight', e.target.value)} />
          </div>
          <div>
            <label className="label" htmlFor="sortOrder">Order</label>
            <input id="sortOrder" className="input" type="number" min={0} value={form.sortOrder}
              onChange={(e) => set('sortOrder', e.target.value)} />
          </div>
        </div>
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" checked={form.critical} onChange={(e) => set('critical', e.target.checked)} />
          Critical: a gap here blocks approval
        </label>
        <div className="flex justify-end gap-2">
          <button type="button" className="btn-secondary" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn-primary">Save</button>
        </div>
      </form>
    </Modal>
  );
}

export default function ChecklistAdmin() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState(null);
  const [editing, setEditing] = useState(null);

  const load = useCallback(() => api.checklist(true).then(setItems).catch(setError), []);
  useEffect(() => {
    load();
  }, [load]);

  async function toggle(item) {
    try {
      await api.updateChecklistItem(item.id, { ...item, active: !item.active });
      load();
    } catch (err) {
      setError(err);
    }
  }

  return (
    <>
      <PageHeader
        title="Review checklist"
        subtitle="The questions every review answers. Retired items stay on past reviews but leave new ones."
        actions={
          <button type="button" className="btn-primary"
            onClick={() => setEditing({ ...BLANK, sortOrder: (items?.at(-1)?.sortOrder ?? 0) + 10 })}>
            Add item
          </button>
        }
      />
      <ErrorNotice error={error} onDismiss={() => setError(null)} />
      {!items ? <Spinner /> : (
        <div className="card overflow-hidden">
          <table className="min-w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-4 py-3">Item</th>
                <th className="px-4 py-3">Category</th>
                <th className="px-4 py-3 text-center">Weight</th>
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {items.map((i) => (
                <tr key={i.id} className={i.active ? '' : 'bg-slate-50 text-slate-400'}>
                  <td className="px-4 py-3">
                    <span className="mr-2 font-mono text-xs">{i.code}</span>
                    {i.question}
                    {i.critical && <span className="ml-2 rounded bg-rose-50 px-1.5 py-0.5 text-xs font-medium text-rose-700">Critical</span>}
                    {!i.active && <span className="ml-2 text-xs">(retired)</span>}
                  </td>
                  <td className="px-4 py-3">{CATEGORY_LABELS[i.category]}</td>
                  <td className="px-4 py-3 text-center tabular-nums">{i.weight}</td>
                  <td className="whitespace-nowrap px-4 py-3 text-right">
                    <button type="button" className="btn-ghost !px-2 !py-1 text-xs" onClick={() => setEditing(i)}>Edit</button>
                    <button type="button" className="btn-ghost !px-2 !py-1 text-xs" onClick={() => toggle(i)}>
                      {i.active ? 'Retire' : 'Restore'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {editing && <ItemDialog initial={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); load(); }} />}
    </>
  );
}
