import {
  ACCESS_METHOD_LABELS,
  AI_DATA_USE_LABELS,
  AI_MODEL_TYPE_LABELS,
  APPLICATION_TYPE_LABELS,
  DATA_TYPE_LABELS,
  ENCRYPTION_LEVEL_LABELS,
  KEY_MANAGEMENT_LABELS,
  MAINTAINER_LABELS,
  PRODUCT_TYPE_LABELS,
  STORAGE_TYPE_LABELS,
  TLS_LABELS,
  USER_TYPE_LABELS,
  reviewFlags,
} from '../lib/intake';

export function Tags({ values, labels, tone = 'slate' }) {
  if (!values?.length) return <span className="text-sm text-slate-400">—</span>;
  const styles = {
    slate: 'bg-slate-100 text-slate-700',
    indigo: 'bg-indigo-50 text-indigo-700',
    amber: 'bg-amber-50 text-amber-800',
  };
  return (
    <span className="flex flex-wrap gap-1.5">
      {values.map((v) => (
        <span key={v} className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${styles[tone]}`}>{labels[v] ?? v}</span>
      ))}
    </span>
  );
}

function Block({ title, children }) {
  return (
    <section className="card space-y-4 p-5">
      <h2 className="font-semibold">{title}</h2>
      {children}
    </section>
  );
}

function Text({ label, value }) {
  return (
    <div>
      <h3 className="text-xs font-medium uppercase tracking-wide text-slate-400">{label}</h3>
      <p className="mt-1 whitespace-pre-wrap text-sm text-slate-800">{value || '—'}</p>
    </div>
  );
}

function Fact({ label, children }) {
  return (
    <div>
      <dt className="text-xs font-medium uppercase tracking-wide text-slate-400">{label}</dt>
      <dd className="mt-1 text-sm text-slate-800">{children || '—'}</dd>
    </div>
  );
}

const yesNo = (v) => (v === true ? 'Yes' : v === false ? 'No' : null);

/** Everything the requester answered in the intake, laid out for reviewers. */
export default function IntakeView({ intake }) {
  const flags = reviewFlags(intake);
  return (
    <div className="space-y-6">
      {flags.length > 0 && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900" data-testid="review-flags">
          <p className="font-semibold">Worth a closer look</p>
          <ul className="mt-1 list-disc pl-5">
            {flags.map((f) => <li key={f}>{f}</li>)}
          </ul>
        </div>
      )}

      <Block title="Requirements">
        <Text label="What the solution needs to do" value={intake.requirements} />
        <Text label="How the chosen solution meets them" value={intake.requirementsFit} />
        <Text label="Assumptions" value={intake.assumptions} />
      </Block>

      <Block title="Solution">
        <dl className="grid gap-5 sm:grid-cols-3">
          <Fact label="Application type">{APPLICATION_TYPE_LABELS[intake.applicationType]}</Fact>
          <Fact label="Hosted at">{intake.hostingLocation}</Fact>
          <Fact label="Maintained by">{MAINTAINER_LABELS[intake.maintainedBy]}</Fact>
        </dl>
        {intake.maintenanceNotes && <Text label="Maintenance" value={intake.maintenanceNotes} />}
        <Text label="Technical summary" value={intake.technicalSummary} />
      </Block>

      <Block title="Tags">
        <dl className="grid gap-5 sm:grid-cols-2">
          <Fact label="User types"><Tags values={intake.userTypes} labels={USER_TYPE_LABELS} /></Fact>
          <Fact label="Access"><Tags values={intake.accessMethods} labels={ACCESS_METHOD_LABELS} /></Fact>
          <Fact label="Data"><Tags values={intake.dataTypes} labels={DATA_TYPE_LABELS} tone="indigo" /></Fact>
          <Fact label="Product type">{PRODUCT_TYPE_LABELS[intake.productType]}</Fact>
        </dl>
      </Block>

      <Block title="AI capabilities">
        {intake.usesAi === null || intake.usesAi === undefined ? (
          <p className="text-sm text-slate-500">Not answered yet.</p>
        ) : !intake.usesAi ? (
          <p className="text-sm text-slate-700">The solution doesn't use AI.</p>
        ) : (
          <>
            <dl className="grid gap-5 sm:grid-cols-2">
              <Fact label="Model or service">{intake.ai?.model}</Fact>
              <Fact label="Type"><Tags values={intake.ai?.modelTypes} labels={AI_MODEL_TYPE_LABELS} /></Fact>
              <Fact label="Data use">{AI_DATA_USE_LABELS[intake.ai?.dataUse]}</Fact>
              <Fact label="Sensitive data sent to the model">{yesNo(intake.ai?.sensitiveDataShared)}</Fact>
            </dl>
            {intake.ai?.sensitiveDataDetails && <Text label="Sensitive data shared" value={intake.ai.sensitiveDataDetails} />}
            {intake.ai?.notes && <Text label="Other AI details" value={intake.ai.notes} />}
          </>
        )}
      </Block>

      <Block title="Data flow">
        {intake.diagramNotes && <Text label="Diagram notes" value={intake.diagramNotes} />}
        <Text label="How data moves" value={intake.dataFlowSummary} />
        {intake.connections?.length > 0 && (
          <div className="overflow-x-auto rounded-lg border border-slate-200">
            <table className="w-full text-sm">
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-3 py-2 font-medium">From</th>
                  <th className="px-3 py-2 font-medium">To</th>
                  <th className="px-3 py-2 font-medium">Protocol</th>
                  <th className="px-3 py-2 font-medium">Port</th>
                  <th className="px-3 py-2 font-medium">Data</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {intake.connections.map((c) => (
                  <tr key={`${c.source}-${c.destination}-${c.protocol}-${c.port}`}>
                    <td className="px-3 py-2">{c.source}</td>
                    <td className="px-3 py-2">{c.destination}</td>
                    <td className="px-3 py-2">{c.protocol}</td>
                    <td className="px-3 py-2 font-mono text-xs">{c.port || '—'}</td>
                    <td className="px-3 py-2 text-slate-600">{c.data || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Block>

      <Block title="Encryption">
        <dl className="grid gap-5 sm:grid-cols-3">
          <Fact label="Stores data">{yesNo(intake.storesData)}</Fact>
          <Fact label="Minimum TLS">{TLS_LABELS[intake.transit?.minimumTls]}</Fact>
          <Fact label="Mutual TLS">{yesNo(intake.transit?.mutualTls)}</Fact>
        </dl>
        {intake.storesData && (
          <dl className="grid gap-5 sm:grid-cols-2">
            <Fact label="Storage"><Tags values={intake.storage?.storageTypes} labels={STORAGE_TYPE_LABELS} /></Fact>
            <Fact label="At rest">
              <Tags values={intake.storage?.encryptionLevels} labels={ENCRYPTION_LEVEL_LABELS}
                tone={intake.storage?.encryptionLevels?.includes('NONE') ? 'amber' : 'slate'} />
            </Fact>
            <Fact label="Algorithm">{intake.storage?.algorithm}</Fact>
            <Fact label="Keys">{KEY_MANAGEMENT_LABELS[intake.storage?.keyManagement]}</Fact>
          </dl>
        )}
        {intake.storage?.notes && <Text label="Storage notes" value={intake.storage.notes} />}
        {intake.transit?.notes && <Text label="Transit notes" value={intake.transit.notes} />}
      </Block>
    </div>
  );
}
