import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import AssistantPanel from '../components/AssistantPanel';
import { Chips, ConnectionsEditor, Field, Select, YesNo } from '../components/IntakeFields';
import { ErrorNotice, PageHeader, Spinner } from '../components/ui';
import { api } from '../lib/api';
import { AUTH_LABELS, CLASSIFICATION_LABELS, HOSTING_LABELS } from '../lib/format';
import {
  ACCESS_METHOD_LABELS,
  AI_DATA_USE_LABELS,
  AI_MODEL_TYPE_LABELS,
  APPLICATION_TYPE_LABELS,
  DATA_TYPE_LABELS,
  DIAGRAM_TIPS,
  EMPTY_INTAKE,
  ENCRYPTION_LEVEL_LABELS,
  KEY_MANAGEMENT_LABELS,
  MAINTAINER_LABELS,
  PRODUCT_TYPE_LABELS,
  STORAGE_TYPE_LABELS,
  TLS_LABELS,
  USER_TYPE_LABELS,
  fromServer,
  impliedClassification,
  sectionGaps,
  toServer,
} from '../lib/intake';

const EMPTY = {
  title: '',
  vendor: '',
  purpose: '',
  dataClassification: null,
  hostingModel: 'SAAS',
  authModel: 'SSO_OIDC',
  integrations: '',
  expectedUsers: '',
  intake: EMPTY_INTAKE,
};

const SECTIONS = [
  ['basics', 'Basics'],
  ['problem', 'Problem and requirements'],
  ['solution', 'Solution'],
  ['tags', 'Tags'],
  ['ai', 'AI capabilities'],
  ['diagram', 'Architecture diagram'],
  ['dataflow', 'Data flow'],
  ['encryption', 'Encryption'],
];

function Section({ id, title, intro, gaps, children }) {
  return (
    <section id={id} className="card scroll-mt-6 space-y-5 p-6" aria-labelledby={`${id}-title`}>
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h2 id={`${id}-title`} className="text-base font-semibold">{title}</h2>
          {intro && <p className="mt-1 text-sm text-slate-500">{intro}</p>}
        </div>
        {gaps && (
          <span className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${
            gaps.length === 0 ? 'bg-emerald-50 text-emerald-700' : 'bg-amber-50 text-amber-800'}`}>
            {gaps.length === 0 ? 'Complete' : `${gaps.length} to answer`}
          </span>
        )}
      </div>
      {children}
    </section>
  );
}

export default function RequestForm() {
  const { id } = useParams();
  const editing = Boolean(id);
  const navigate = useNavigate();
  const [form, setForm] = useState(editing ? null : EMPTY);
  const [version, setVersion] = useState(null);
  const [attachmentCount, setAttachmentCount] = useState(0);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!editing) return;
    api
      .getRequest(id)
      .then((r) => {
        setVersion(r.version);
        setAttachmentCount(r.attachments.length);
        setForm({
          title: r.title,
          vendor: r.vendor,
          purpose: r.purpose,
          dataClassification: r.dataClassification,
          hostingModel: r.hostingModel,
          authModel: r.authModel,
          integrations: r.integrations ?? '',
          expectedUsers: r.expectedUsers ?? '',
          intake: fromServer(r.intake),
        });
      })
      .catch(setError);
  }, [editing, id]);

  const gaps = useMemo(() => (form ? sectionGaps(form.intake) : null), [form]);

  if (!form) return error ? <ErrorNotice error={error} /> : <Spinner />;
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const intake = form.intake;
  const setIntake = (key, value) => setForm({ ...form, intake: { ...intake, [key]: value } });
  const setNested = (group, key, value) => setIntake(group, { ...intake[group], [key]: value });
  const text = (key) => (e) => setIntake(key, e.target.value);
  const fieldError = (key) => error?.fields?.[key];
  const implied = impliedClassification(intake.dataTypes);
  const remaining = Object.values(gaps).reduce((n, g) => n + g.length, 0);

  async function submit(e) {
    e.preventDefault();
    if (!implied && !form.dataClassification) {
      setError({ message: 'Pick the types of data the solution handles, in the Tags section, before saving.' });
      document.getElementById('tags')?.scrollIntoView?.({ behavior: 'smooth' });
      return;
    }
    setBusy(true);
    setError(null);
    const body = {
      ...form,
      dataClassification: implied ?? form.dataClassification,
      expectedUsers: form.expectedUsers === '' ? null : Number(form.expectedUsers),
      intake: toServer(intake),
    };
    try {
      const saved = editing ? await api.updateRequest(id, { ...body, version }) : await api.createRequest(body);
      navigate(`/requests/${saved.id}`);
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  return (
    <>
      <PageHeader
        title={editing ? 'Edit request' : 'New review request'}
        subtitle="Tell reviewers what problem this solves, how the solution works and how it protects data. Save a draft at any time; everything marked * is needed before you can submit."
      />
      <div className="grid gap-6 lg:grid-cols-[13rem_1fr]">
        <nav aria-label="Form sections" className="hidden lg:block">
          <ol className="sticky top-6 space-y-1 text-sm">
            {SECTIONS.map(([key, label]) => {
              const open = gaps[key]?.length ?? 0;
              return (
                <li key={key}>
                  <a href={`#${key}`} className="flex items-center justify-between rounded-lg px-3 py-1.5 text-slate-600 hover:bg-slate-100">
                    {label}
                    {key !== 'basics' && (
                      <span className={open === 0 ? 'text-emerald-600' : 'text-xs text-amber-700'}>
                        {open === 0 ? '✓' : open}
                      </span>
                    )}
                  </a>
                </li>
              );
            })}
            <li className="px-3 pt-3 text-xs text-slate-500">
              {remaining === 0 ? 'Everything needed to submit is answered.' : `${remaining} answers left before you can submit.`}
            </li>
          </ol>
        </nav>

        <form onSubmit={submit} className="min-w-0 space-y-6">
          <ErrorNotice error={error} />

          <Section id="basics" title="Basics">
            <div className="grid gap-5 sm:grid-cols-2">
              <Field id="title" label="What are you adopting?" error={fieldError('title')} required>
                <input id="title" className="input" required maxLength={200} placeholder="e.g. Customer survey platform"
                  value={form.title} onChange={set('title')} />
              </Field>
              <Field id="vendor" label="Vendor or product" error={fieldError('vendor')} required
                hint="For something we build ourselves, name the team.">
                <input id="vendor" className="input" required maxLength={200} value={form.vendor} onChange={set('vendor')} />
              </Field>
            </div>
            <Field id="purpose" label="Business problem" error={fieldError('purpose')} required
              hint="What problem does this solve, for whom, and what happens today without it?">
              <textarea id="purpose" className="input min-h-28" required maxLength={5000} value={form.purpose} onChange={set('purpose')} />
            </Field>
            <div className="sm:w-1/3">
              <Field id="expectedUsers" label="Expected users" error={fieldError('expectedUsers')}>
                <input id="expectedUsers" className="input" type="number" min={0} value={form.expectedUsers} onChange={set('expectedUsers')} />
              </Field>
            </div>
          </Section>

          <Section id="problem" title="Problem and requirements" gaps={gaps.problem}
            intro="Reviewers check the solution against what the business needs, so be specific.">
            <Field id="requirements" label="Requirements for the solution" required
              hint="Functional and non-functional: features, users, availability, compliance, integrations, budget.">
              <textarea id="requirements" className="input min-h-28" maxLength={5000} value={intake.requirements} onChange={text('requirements')} />
            </Field>
            <Field id="requirementsFit" label="How the chosen solution meets them" required
              hint="Walk through the requirements. Mention any it only partly meets and the alternatives you ruled out.">
              <textarea id="requirementsFit" className="input min-h-28" maxLength={5000} value={intake.requirementsFit} onChange={text('requirementsFit')} />
            </Field>
            <Field id="assumptions" label="Assumptions"
              hint="Anything that has to be true for this to work, such as an existing identity provider, a network route or a team's time.">
              <textarea id="assumptions" className="input min-h-20" maxLength={5000} value={intake.assumptions} onChange={text('assumptions')} />
            </Field>
          </Section>

          <Section id="solution" title="Solution" gaps={gaps.solution}>
            <div className="grid gap-5 sm:grid-cols-2">
              <Select id="applicationType" label="Type of application" required options={APPLICATION_TYPE_LABELS}
                value={intake.applicationType} onChange={(v) => setIntake('applicationType', v)} />
              <Field id="hostingModel" label="Hosting model">
                <select id="hostingModel" className="input" value={form.hostingModel} onChange={set('hostingModel')}>
                  {Object.entries(HOSTING_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                </select>
              </Field>
            </div>
            <Field id="hostingLocation" label="Where it is hosted" required
              hint="Provider and region or data center, e.g. Vendor's AWS tenancy, us-east-1.">
              <input id="hostingLocation" className="input" maxLength={500} value={intake.hostingLocation} onChange={text('hostingLocation')} />
            </Field>
            <div className="grid gap-5 sm:grid-cols-2">
              <Select id="maintainedBy" label="Who maintains it" required options={MAINTAINER_LABELS}
                value={intake.maintainedBy} onChange={(v) => setIntake('maintainedBy', v)} />
              <Field id="authModel" label="How users sign in">
                <select id="authModel" className="input" value={form.authModel} onChange={set('authModel')}>
                  {Object.entries(AUTH_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                </select>
              </Field>
            </div>
            <Field id="maintenanceNotes" label="Maintenance details" hint="Who patches it, who owns configuration, support contacts.">
              <input id="maintenanceNotes" className="input" maxLength={1000} value={intake.maintenanceNotes} onChange={text('maintenanceNotes')} />
            </Field>
            <Field id="technicalSummary" label="Technical summary" required
              hint="How it is built and runs: main components, how users reach it, where data lives, how it scales and recovers.">
              <textarea id="technicalSummary" className="input min-h-28" maxLength={8000} value={intake.technicalSummary} onChange={text('technicalSummary')} />
            </Field>
            <Field id="integrations" label="Integrations" error={fieldError('integrations')}
              hint="Other systems it connects to. List the details in Data flow.">
              <textarea id="integrations" className="input min-h-20" maxLength={2000} value={form.integrations} onChange={set('integrations')} />
            </Field>
          </Section>

          <Section id="tags" title="Tags" gaps={gaps.tags} intro="Reviewers and the approved solutions list filter by these.">
            <Chips label="User types" required options={USER_TYPE_LABELS} value={intake.userTypes}
              onChange={(v) => setIntake('userTypes', v)} />
            <Chips label="How users access it" required options={ACCESS_METHOD_LABELS} value={intake.accessMethods}
              onChange={(v) => setIntake('accessMethods', v)} />
            <Chips label="Types of data" required options={DATA_TYPE_LABELS} value={intake.dataTypes}
              onChange={(v) => setIntake('dataTypes', v)}
              hint={implied
                ? `This makes the request ${CLASSIFICATION_LABELS[implied]}.${['CONFIDENTIAL', 'RESTRICTED'].includes(implied) ? ' An architecture diagram is needed to submit.' : ''}`
                : form.dataClassification
                  ? `Currently classified ${CLASSIFICATION_LABELS[form.dataClassification]}. Pick data types to set it here.`
                  : 'The most sensitive type picked sets the data classification.'} />
            <Chips label="Product type" required multiple={false} options={PRODUCT_TYPE_LABELS} value={intake.productType}
              onChange={(v) => setIntake('productType', v)} />
          </Section>

          <Section id="ai" title="AI capabilities" gaps={gaps.ai}>
            <YesNo label="Does the solution use AI or machine learning?" required value={intake.usesAi}
              onChange={(v) => setIntake('usesAi', v)}
              hint="Include AI features built into a vendor product, such as summaries or assistants." />
            {intake.usesAi && (
              <div className="space-y-5 border-l-2 border-indigo-100 pl-4">
                <Field id="aiModel" label="Which model or AI service?" required
                  hint="The provider and model name if known, e.g. a vendor-hosted LLM, an open-weight model we run.">
                  <input id="aiModel" className="input" maxLength={300} value={intake.ai.model}
                    onChange={(e) => setNested('ai', 'model', e.target.value)} />
                </Field>
                <Chips label="Type of model" required options={AI_MODEL_TYPE_LABELS} value={intake.ai.modelTypes}
                  onChange={(v) => setNested('ai', 'modelTypes', v)} />
                <Chips label="How is our data used?" required multiple={false} options={AI_DATA_USE_LABELS}
                  value={intake.ai.dataUse} onChange={(v) => setNested('ai', 'dataUse', v)}
                  hint="Check the vendor's terms or data processing agreement for training and retention." />
                <YesNo label="Will sensitive data be sent to the model?" required value={intake.ai.sensitiveDataShared}
                  onChange={(v) => setNested('ai', 'sensitiveDataShared', v)} />
                {intake.ai.sensitiveDataShared && (
                  <Field id="aiSensitive" label="What sensitive data, and why?" required>
                    <textarea id="aiSensitive" className="input min-h-20" maxLength={2000} value={intake.ai.sensitiveDataDetails}
                      onChange={(e) => setNested('ai', 'sensitiveDataDetails', e.target.value)} />
                  </Field>
                )}
                <Field id="aiNotes" label="Other AI details" hint="Retention, opt-outs, human review of outputs, guardrails.">
                  <textarea id="aiNotes" className="input min-h-20" maxLength={2000} value={intake.ai.notes}
                    onChange={(e) => setNested('ai', 'notes', e.target.value)} />
                </Field>
              </div>
            )}
          </Section>

          <Section id="diagram" title="Architecture diagram"
            intro={editing
              ? `${attachmentCount} file${attachmentCount === 1 ? '' : 's'} attached. Add or remove files on the request page.`
              : 'Save the draft, then attach the diagram on the request page as a PDF, PNG or JPG.'}>
            <div className="rounded-lg bg-slate-50 p-4">
              <p className="text-sm font-medium text-slate-700">What a good diagram shows</p>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-600">
                {DIAGRAM_TIPS.map((t) => <li key={t}>{t}</li>)}
              </ul>
            </div>
            <Field id="diagramNotes" label="Notes on the diagram" hint="Anything the picture doesn't make clear.">
              <textarea id="diagramNotes" className="input min-h-20" maxLength={3000} value={intake.diagramNotes} onChange={text('diagramNotes')} />
            </Field>
          </Section>

          <Section id="dataflow" title="Data flow" gaps={gaps.dataflow}
            intro="How data enters, moves through and leaves the solution. Describe it, list the connections, or both.">
            <Field id="dataFlowSummary" label="Data flow description">
              <textarea id="dataFlowSummary" className="input min-h-24" maxLength={5000} value={intake.dataFlowSummary} onChange={text('dataFlowSummary')} />
            </Field>
            <ConnectionsEditor value={intake.connections} onChange={(v) => setIntake('connections', v)} />
          </Section>

          <Section id="encryption" title="Encryption" gaps={gaps.encryption}>
            <YesNo label="Does the solution store data?" required value={intake.storesData}
              onChange={(v) => setIntake('storesData', v)}
              hint="Including caches, logs, backups and copies on user devices." />
            {intake.storesData && (
              <div className="space-y-5 border-l-2 border-indigo-100 pl-4">
                <Chips label="Type of storage" required options={STORAGE_TYPE_LABELS} value={intake.storage.storageTypes}
                  onChange={(v) => setNested('storage', 'storageTypes', v)} />
                <Chips label="How stored data is encrypted" required options={ENCRYPTION_LEVEL_LABELS}
                  value={intake.storage.encryptionLevels} onChange={(v) => setNested('storage', 'encryptionLevels', v)} />
                <div className="grid gap-5 sm:grid-cols-2">
                  <Field id="algorithm" label="Algorithm" hint="e.g. AES-256-GCM">
                    <input id="algorithm" className="input" maxLength={200} value={intake.storage.algorithm}
                      onChange={(e) => setNested('storage', 'algorithm', e.target.value)} />
                  </Field>
                  <Select id="keyManagement" label="Who manages the keys" required options={KEY_MANAGEMENT_LABELS}
                    value={intake.storage.keyManagement} onChange={(v) => setNested('storage', 'keyManagement', v)} />
                </div>
                <Field id="storageNotes" label="Storage notes" hint="Retention, backups, data residency.">
                  <textarea id="storageNotes" className="input min-h-20" maxLength={2000} value={intake.storage.notes}
                    onChange={(e) => setNested('storage', 'notes', e.target.value)} />
                </Field>
              </div>
            )}
            <div className="space-y-5 border-t border-slate-100 pt-5">
              <p className="text-sm font-medium text-slate-700">Data in transit</p>
              <div className="grid gap-5 sm:grid-cols-2">
                <Select id="minimumTls" label="Minimum TLS version" required options={TLS_LABELS}
                  value={intake.transit.minimumTls} onChange={(v) => setNested('transit', 'minimumTls', v)} />
                <YesNo label="Mutual TLS between services?" value={intake.transit.mutualTls}
                  onChange={(v) => setNested('transit', 'mutualTls', v)} />
              </div>
              <Field id="transitNotes" label="Transit notes" hint="Certificates, internal traffic, VPN or private links.">
                <textarea id="transitNotes" className="input min-h-20" maxLength={2000} value={intake.transit.notes}
                  onChange={(e) => setNested('transit', 'notes', e.target.value)} />
              </Field>
            </div>
          </Section>

          <div className="card sticky bottom-4 flex flex-wrap items-center justify-between gap-3 p-4">
            <p className="text-sm text-slate-500">
              {remaining === 0 ? 'Ready to submit once saved.' : `${remaining} answers left before you can submit. You can save a draft now.`}
            </p>
            <div className="flex gap-2">
              <Link className="btn-secondary" to={editing ? `/requests/${id}` : '/requests'}>Cancel</Link>
              <button className="btn-primary" type="submit" disabled={busy}>
                {busy ? 'Saving…' : editing ? 'Save changes' : 'Save draft'}
              </button>
            </div>
          </div>
        </form>
      </div>
      <AssistantPanel getDraft={() => ({
        title: form.title,
        vendor: form.vendor,
        businessProblem: form.purpose,
        hostingModel: form.hostingModel,
        signIn: form.authModel,
        integrations: form.integrations,
        expectedUsers: form.expectedUsers,
        classification: implied ?? form.dataClassification,
        intake: toServer(intake),
        stillMissing: gaps,
      })} />
    </>
  );
}
