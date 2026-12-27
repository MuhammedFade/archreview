// Labels, empty values and checks for the architecture review intake.
// The checks mirror IntakeReadiness on the server, so the form can show progress as people type.
// The server stays the authority: it refuses to submit an incomplete intake.

export const APPLICATION_TYPE_LABELS = {
  WEB_APPLICATION: 'Web application',
  MOBILE_APPLICATION: 'Mobile app',
  DESKTOP_APPLICATION: 'Desktop application',
  API_OR_SERVICE: 'API or back-end service',
  SAAS_PLATFORM: 'SaaS platform',
  DATA_OR_ANALYTICS: 'Data or analytics',
  INTEGRATION_OR_MIDDLEWARE: 'Integration or middleware',
  INFRASTRUCTURE: 'Infrastructure',
  OTHER: 'Other',
};

export const MAINTAINER_LABELS = {
  INTERNAL_IT: 'Internal IT',
  BUSINESS_TEAM: 'Business team',
  VENDOR: 'Vendor',
  CONTRACTOR: 'Contractor',
  SHARED: 'Shared',
};

export const USER_TYPE_LABELS = {
  INTERNAL: 'Internal staff',
  EXTERNAL: 'External',
  CONTRACTOR: 'Contractors',
  PARTNER: 'Partners',
  CUSTOMER: 'Customers',
  PUBLIC: 'Public',
};

export const ACCESS_METHOD_LABELS = {
  WEB_BROWSER: 'Web browser',
  MOBILE_APP: 'Mobile app',
  DESKTOP_CLIENT: 'Desktop client',
  VPN_ONLY: 'Corporate network or VPN only',
  SSO_PORTAL: 'SSO portal',
  API: 'API',
  PUBLIC_INTERNET: 'Open on the public internet',
};

export const DATA_TYPE_LABELS = {
  PUBLIC: 'Public',
  INTERNAL: 'Internal',
  CONFIDENTIAL: 'Confidential',
  RESTRICTED: 'Restricted or classified',
  PERSONAL_DATA: 'Personal data (PII)',
  FINANCIAL: 'Financial',
  HEALTH: 'Health',
  PAYMENT_CARD: 'Payment card',
  CREDENTIALS_OR_SECRETS: 'Credentials or secrets',
};

/** The classification each data type implies; the highest one picked decides the request's classification. */
export const DATA_TYPE_IMPLIES = {
  PUBLIC: 'PUBLIC',
  INTERNAL: 'INTERNAL',
  CONFIDENTIAL: 'CONFIDENTIAL',
  RESTRICTED: 'RESTRICTED',
  PERSONAL_DATA: 'CONFIDENTIAL',
  FINANCIAL: 'CONFIDENTIAL',
  HEALTH: 'RESTRICTED',
  PAYMENT_CARD: 'RESTRICTED',
  CREDENTIALS_OR_SECRETS: 'RESTRICTED',
};

const LEVELS = ['PUBLIC', 'INTERNAL', 'CONFIDENTIAL', 'RESTRICTED'];

export const PRODUCT_TYPE_LABELS = {
  COTS: 'COTS (off the shelf)',
  SAAS_SUBSCRIPTION: 'SaaS subscription',
  INTERNAL_DEVELOPMENT: 'Internal development',
  VENDOR_CUSTOMIZED: 'Vendor customized',
  OPEN_SOURCE: 'Open source',
};

export const AI_MODEL_TYPE_LABELS = {
  VENDOR_HOSTED_LLM: 'Vendor-hosted LLM (API)',
  SELF_HOSTED_OPEN_MODEL: 'Self-hosted open-weight model',
  EMBEDDED_VENDOR_FEATURE: 'AI feature built into the product',
  FINE_TUNED_MODEL: 'Fine-tuned or custom model',
  TRADITIONAL_ML: 'Traditional machine learning',
};

export const AI_DATA_USE_LABELS = {
  PROCESSING_ONLY: 'Processing only, never used for training',
  TRAINING_OR_FINE_TUNING: 'Also used to train or fine-tune models',
  UNKNOWN: "Not known yet",
};

export const STORAGE_TYPE_LABELS = {
  STRUCTURED_DATABASE: 'Structured database',
  OBJECT_STORAGE: 'Unstructured or object storage',
  FILE_SHARE: 'File share',
  DATA_WAREHOUSE: 'Data warehouse or lake',
  SEARCH_OR_CACHE: 'Search index or cache',
  END_USER_DEVICE: 'End-user devices',
  OTHER: 'Other',
};

export const ENCRYPTION_LEVEL_LABELS = {
  NONE: 'Not encrypted',
  DISK_OR_VOLUME: 'Disk or volume',
  DATABASE_TDE: 'Database (TDE)',
  FILE_LEVEL: 'File level',
  FIELD_OR_COLUMN: 'Field or column level',
  APPLICATION_LEVEL: 'Application level',
};

export const KEY_MANAGEMENT_LABELS = {
  PROVIDER_MANAGED: 'Cloud provider managed',
  CUSTOMER_MANAGED_KMS: 'Our keys in a KMS',
  HSM: 'Hardware security module',
  VENDOR_MANAGED: 'Vendor managed',
  UNKNOWN: 'Not known yet',
};

export const TLS_LABELS = {
  TLS_1_3: 'TLS 1.3',
  TLS_1_2: 'TLS 1.2',
  TLS_1_1_OR_OLDER: 'TLS 1.1 or older',
  NONE: 'Not encrypted',
  UNKNOWN: 'Not known yet',
};

/** Diagrams can only be PDF, PNG or JPG; the server checks the file's content too. */
export const DIAGRAM_ACCEPT = '.pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg';

export function isAllowedDiagram(name) {
  return /\.(pdf|png|jpe?g)$/i.test(name ?? '');
}

export const DIAGRAM_TIPS = [
  'Draw the boundary of what is in scope, and label anything outside it (identity provider, other systems, the internet).',
  'Show every component: users, apps, APIs, databases, storage, queues and third-party services.',
  'Draw each connection as an arrow in the direction data moves.',
  'Label each connection with the protocol and port, for example HTTPS 443, SFTP 22 or PostgreSQL 5432 over TLS.',
  'Mark trust zones: the internet, the vendor, our cloud, the corporate network.',
  'Show where sensitive data is stored and where it leaves our control.',
  'Add the date and a version, and export it as a PDF, PNG or JPG. Other file types can\'t be attached.',
];

export const EMPTY_INTAKE = {
  requirements: '',
  requirementsFit: '',
  assumptions: '',
  applicationType: '',
  hostingLocation: '',
  maintainedBy: '',
  maintenanceNotes: '',
  technicalSummary: '',
  userTypes: [],
  accessMethods: [],
  dataTypes: [],
  productType: '',
  usesAi: null,
  ai: { model: '', modelTypes: [], dataUse: '', sensitiveDataShared: null, sensitiveDataDetails: '', notes: '' },
  diagramNotes: '',
  dataFlowSummary: '',
  connections: [],
  storesData: null,
  storage: { storageTypes: [], encryptionLevels: [], algorithm: '', keyManagement: '', notes: '' },
  transit: { minimumTls: '', mutualTls: null, notes: '' },
};

/** Fills in any missing keys so the form always has something to bind to. */
export function fromServer(intake) {
  const i = intake ?? {};
  const pick = (obj, empty) => {
    const out = { ...empty };
    Object.keys(empty).forEach((k) => {
      if (obj?.[k] !== undefined && obj[k] !== null) out[k] = obj[k];
    });
    return out;
  };
  return {
    ...pick(i, EMPTY_INTAKE),
    ai: pick(i.ai, EMPTY_INTAKE.ai),
    storage: pick(i.storage, EMPTY_INTAKE.storage),
    transit: pick(i.transit, EMPTY_INTAKE.transit),
    connections: (i.connections ?? []).map((c) => pick(c, EMPTY_CONNECTION)),
  };
}

export const EMPTY_CONNECTION = { source: '', destination: '', protocol: '', port: '', data: '' };

const clean = (v) => (typeof v === 'string' ? (v.trim() === '' ? null : v.trim()) : v);

function cleanObject(obj) {
  const out = {};
  Object.entries(obj).forEach(([k, v]) => {
    out[k] = Array.isArray(v) ? v : clean(v);
  });
  return out;
}

/** Turns the form state into the JSON the API expects: blanks become null, AI and storage drop when answered no. */
export function toServer(intake) {
  const body = cleanObject({ ...intake, ai: undefined, storage: undefined, transit: undefined, connections: undefined });
  body.ai = intake.usesAi ? cleanObject(intake.ai) : null;
  body.storage = intake.storesData ? cleanObject(intake.storage) : null;
  body.transit = cleanObject(intake.transit);
  body.connections = intake.connections
    .map(cleanObject)
    .filter((c) => Object.values(c).some((v) => v !== null));
  return body;
}

/** The classification the picked data types add up to, or null. */
export function impliedClassification(dataTypes) {
  if (!dataTypes?.length) return null;
  return dataTypes.map((t) => DATA_TYPE_IMPLIES[t]).reduce((a, b) => (LEVELS.indexOf(b) > LEVELS.indexOf(a) ? b : a));
}

const blank = (s) => s === null || s === undefined || String(s).trim() === '';
const empty = (a) => !a || a.length === 0;

/** What each section still needs before the request can be submitted, keyed by section id. */
export function sectionGaps(i) {
  const gaps = { problem: [], solution: [], tags: [], ai: [], diagram: [], dataflow: [], encryption: [] };
  if (blank(i.requirements)) gaps.problem.push('List the requirements');
  if (blank(i.requirementsFit)) gaps.problem.push('Explain how the solution meets them');
  if (!i.applicationType) gaps.solution.push('Type of application');
  if (blank(i.hostingLocation)) gaps.solution.push('Where it is hosted');
  if (!i.maintainedBy) gaps.solution.push('Who maintains it');
  if (blank(i.technicalSummary)) gaps.solution.push('Technical summary');
  if (empty(i.userTypes)) gaps.tags.push('User types');
  if (empty(i.accessMethods)) gaps.tags.push('How users access it');
  if (empty(i.dataTypes)) gaps.tags.push('Types of data');
  if (!i.productType) gaps.tags.push('Product type');
  if (i.usesAi === null || i.usesAi === undefined) gaps.ai.push('Whether it uses AI');
  else if (i.usesAi) {
    if (blank(i.ai.model)) gaps.ai.push('The model or AI service');
    if (empty(i.ai.modelTypes)) gaps.ai.push('Type of model');
    if (!i.ai.dataUse) gaps.ai.push('Processing only or training');
    if (i.ai.sensitiveDataShared === null || i.ai.sensitiveDataShared === undefined) gaps.ai.push('Whether sensitive data is shared');
    else if (i.ai.sensitiveDataShared && blank(i.ai.sensitiveDataDetails)) gaps.ai.push('What sensitive data is shared');
  }
  const connections = i.connections.filter((c) => Object.values(c).some((v) => !blank(v)));
  if (blank(i.dataFlowSummary) && connections.length === 0) gaps.dataflow.push('Describe the data flow or add connections');
  connections.forEach((c, n) => {
    if (blank(c.source) || blank(c.destination) || blank(c.protocol)) {
      gaps.dataflow.push(`Connection ${n + 1} needs a source, destination and protocol`);
    }
  });
  if (i.storesData === null || i.storesData === undefined) gaps.encryption.push('Whether it stores data');
  else if (i.storesData) {
    if (empty(i.storage.storageTypes)) gaps.encryption.push('Type of storage');
    if (empty(i.storage.encryptionLevels)) gaps.encryption.push('How stored data is encrypted');
    if (!i.storage.keyManagement) gaps.encryption.push('Who manages the keys');
  }
  if (!i.transit.minimumTls) gaps.encryption.push('Minimum TLS version');
  return gaps;
}

/** Answers that deserve a reviewer's attention, worded for the review page. */
export function reviewFlags(i) {
  if (!i) return [];
  const flags = [];
  const sensitive = ['CONFIDENTIAL', 'RESTRICTED'].includes(impliedClassification(i.dataTypes));
  if (i.usesAi && i.ai?.dataUse === 'TRAINING_OR_FINE_TUNING') flags.push('Data may be used to train or fine-tune AI models.');
  if (i.usesAi && i.ai?.dataUse === 'UNKNOWN') flags.push("It isn't known yet whether the AI provider trains on our data.");
  if (i.usesAi && i.ai?.sensitiveDataShared) flags.push('Sensitive data is shared with an AI model.');
  if (i.storesData && i.storage?.encryptionLevels?.includes('NONE')) flags.push('Some stored data is not encrypted.');
  if (i.storesData && i.storage?.keyManagement === 'UNKNOWN') flags.push('Nobody has confirmed who manages the encryption keys.');
  if (['TLS_1_1_OR_OLDER', 'NONE'].includes(i.transit?.minimumTls)) flags.push('Data in transit allows TLS older than 1.2 or no encryption.');
  if (i.transit?.minimumTls === 'UNKNOWN') flags.push('The minimum TLS version is not known yet.');
  if (sensitive && i.accessMethods?.includes('PUBLIC_INTERNET')) flags.push('Sensitive data is reachable from the public internet.');
  if (sensitive && i.userTypes?.some((u) => ['EXTERNAL', 'CONTRACTOR', 'PARTNER', 'PUBLIC'].includes(u))) {
    flags.push('People outside the company can reach sensitive data.');
  }
  return flags;
}
