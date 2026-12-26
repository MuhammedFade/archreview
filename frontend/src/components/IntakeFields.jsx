import { EMPTY_CONNECTION } from '../lib/intake';

export function Field({ id, label, error, hint, children, required }) {
  return (
    <div>
      <label className="label" htmlFor={id}>
        {label}
        {required && <span className="ml-1 text-rose-500" aria-hidden="true">*</span>}
      </label>
      {children}
      {hint && !error && <p className="mt-1 text-xs text-slate-500">{hint}</p>}
      {error && <p className="mt-1 text-xs text-rose-600">{error}</p>}
    </div>
  );
}

/** A labelled group of toggle chips; pass multiple={false} for a single choice. */
export function Chips({ label, options, value, onChange, multiple = true, hint, required }) {
  const selected = multiple ? value ?? [] : value ? [value] : [];
  function toggle(key) {
    if (multiple) {
      onChange(selected.includes(key) ? selected.filter((k) => k !== key) : [...selected, key]);
    } else {
      onChange(selected.includes(key) ? '' : key);
    }
  }
  return (
    <div>
      <p className="label" aria-hidden="true">
        {label}
        {required && <span className="ml-1 text-rose-500">*</span>}
        {multiple && <span className="ml-2 text-xs font-normal text-slate-400">Pick all that apply</span>}
      </p>
      <div className="flex flex-wrap gap-2" role="group" aria-label={label}>
        {Object.entries(options).map(([key, text]) => {
          const on = selected.includes(key);
          return (
            <button
              key={key}
              type="button"
              aria-pressed={on}
              onClick={() => toggle(key)}
              className={`rounded-full border px-3 py-1 text-sm transition ${
                on
                  ? 'border-indigo-600 bg-indigo-600 text-white'
                  : 'border-slate-300 bg-white text-slate-700 hover:border-indigo-400 hover:text-indigo-700'
              }`}
            >
              {text}
            </button>
          );
        })}
      </div>
      {hint && <p className="mt-1 text-xs text-slate-500">{hint}</p>}
    </div>
  );
}

/** A yes or no question that starts unanswered. */
export function YesNo({ label, value, onChange, hint, required }) {
  return (
    <div>
      <p className="label" aria-hidden="true">
        {label}
        {required && <span className="ml-1 text-rose-500">*</span>}
      </p>
      <div className="inline-flex overflow-hidden rounded-lg border border-slate-300" role="group" aria-label={label}>
        {[
          [true, 'Yes'],
          [false, 'No'],
        ].map(([v, text]) => (
          <button
            key={text}
            type="button"
            aria-pressed={value === v}
            onClick={() => onChange(value === v ? null : v)}
            className={`px-4 py-1.5 text-sm transition ${
              value === v ? 'bg-indigo-600 text-white' : 'bg-white text-slate-700 hover:bg-slate-50'
            }`}
          >
            {text}
          </button>
        ))}
      </div>
      {hint && <p className="mt-1 text-xs text-slate-500">{hint}</p>}
    </div>
  );
}

export function Select({ id, label, options, value, onChange, hint, required, placeholder = 'Choose…' }) {
  return (
    <Field id={id} label={label} hint={hint} required={required}>
      <select id={id} className="input" value={value ?? ''} onChange={(e) => onChange(e.target.value)}>
        <option value="">{placeholder}</option>
        {Object.entries(options).map(([k, v]) => (
          <option key={k} value={k}>{v}</option>
        ))}
      </select>
    </Field>
  );
}

const COLUMNS = [
  ['source', 'From', 'Laptop agent'],
  ['destination', 'To', 'Vendor API'],
  ['protocol', 'Protocol', 'HTTPS'],
  ['port', 'Port', '443'],
  ['data', 'Data carried', 'Usage events'],
];

/** An editable table of connections between components. */
export function ConnectionsEditor({ value, onChange }) {
  const update = (n, key, v) => onChange(value.map((c, i) => (i === n ? { ...c, [key]: v } : c)));
  return (
    <div>
      <p className="label">Connections</p>
      <p className="mb-2 text-xs text-slate-500">One row per connection, in the direction the data moves.</p>
      {value.length > 0 && (
        <div className="overflow-x-auto rounded-lg border border-slate-200">
          <table className="w-full text-sm">
            <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                {COLUMNS.map(([key, label]) => <th key={key} className="px-2 py-2 font-medium">{label}</th>)}
                <th className="w-10" />
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {value.map((c, n) => (
                // Rows have no id of their own; the position is the identity while editing.
                <tr key={n}>
                  {COLUMNS.map(([key, label, placeholder]) => (
                    <td key={key} className="p-1">
                      <input
                        className="input !px-2 !py-1.5"
                        aria-label={`Connection ${n + 1} ${label.toLowerCase()}`}
                        placeholder={placeholder}
                        maxLength={key === 'data' ? 300 : key === 'port' ? 40 : 200}
                        value={c[key]}
                        onChange={(e) => update(n, key, e.target.value)}
                      />
                    </td>
                  ))}
                  <td className="p-1 text-center">
                    <button type="button" className="text-slate-400 hover:text-rose-600" aria-label={`Remove connection ${n + 1}`}
                      onClick={() => onChange(value.filter((_, i) => i !== n))}>
                      ✕
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <button type="button" className="btn-secondary mt-2 !py-1.5 text-xs" disabled={value.length >= 40}
        onClick={() => onChange([...value, { ...EMPTY_CONNECTION }])}>
        Add connection
      </button>
    </div>
  );
}
