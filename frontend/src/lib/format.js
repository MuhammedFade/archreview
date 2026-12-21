export const STATUS_LABELS = {
  DRAFT: 'Draft',
  SUBMITTED: 'Submitted',
  IN_REVIEW: 'In review',
  CHANGES_REQUESTED: 'Changes requested',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
};

export const STATUS_STYLES = {
  DRAFT: 'bg-slate-100 text-slate-700 ring-slate-500/20',
  SUBMITTED: 'bg-sky-50 text-sky-700 ring-sky-600/20',
  IN_REVIEW: 'bg-indigo-50 text-indigo-700 ring-indigo-600/20',
  CHANGES_REQUESTED: 'bg-amber-50 text-amber-800 ring-amber-600/20',
  APPROVED: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  REJECTED: 'bg-rose-50 text-rose-700 ring-rose-600/20',
};

export const RISK_LABELS = { LOW: 'Low', MEDIUM: 'Medium', HIGH: 'High', CRITICAL: 'Critical' };

export const RISK_STYLES = {
  LOW: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  MEDIUM: 'bg-amber-50 text-amber-800 ring-amber-600/20',
  HIGH: 'bg-orange-50 text-orange-700 ring-orange-600/20',
  CRITICAL: 'bg-rose-50 text-rose-700 ring-rose-600/20',
};

export const RISK_BAR = { LOW: 'bg-emerald-500', MEDIUM: 'bg-amber-400', HIGH: 'bg-orange-500', CRITICAL: 'bg-rose-600' };

export const CLASSIFICATION_LABELS = {
  PUBLIC: 'Public',
  INTERNAL: 'Internal',
  CONFIDENTIAL: 'Confidential',
  RESTRICTED: 'Restricted',
};

export const HOSTING_LABELS = {
  SAAS: 'SaaS',
  VENDOR_HOSTED_CLOUD: 'Vendor-hosted cloud',
  SELF_HOSTED_CLOUD: 'Self-hosted in our cloud',
  ON_PREMISES: 'On premises',
  HYBRID: 'Hybrid',
};

export const AUTH_LABELS = {
  SSO_SAML: 'SSO (SAML)',
  SSO_OIDC: 'SSO (OIDC)',
  LOCAL_ACCOUNTS: 'Local accounts',
  API_KEYS: 'API keys only',
  NONE: 'No authentication',
};

export const CATEGORY_LABELS = {
  SECURITY: 'Security',
  AUTHENTICATION: 'Authentication',
  API: 'APIs',
  DATA: 'Data',
  CLOUD: 'Cloud',
  INTEGRATION: 'Integration',
  MONITORING: 'Monitoring',
  RESILIENCY: 'Resiliency',
  NETWORK: 'Network',
};

export const ROLE_LABELS = { SUBMITTER: 'Submitter', REVIEWER: 'Reviewer', ADMIN: 'Admin' };

export const AUDIT_LABELS = {
  CREATED: 'created the request',
  UPDATED: 'edited the request',
  SUBMITTED: 'submitted for review',
  REVIEW_STARTED: 'started the review',
  REASSIGNED: 'reassigned the review',
  FINDING_RECORDED: 'recorded a finding',
  CHANGES_REQUESTED: 'requested changes',
  APPROVED: 'approved the request',
  REJECTED: 'rejected the request',
  COMMENTED: 'commented',
  ATTACHMENT_ADDED: 'added a file',
  ATTACHMENT_REMOVED: 'removed a file',
};

export function formatDate(iso) {
  if (!iso) return '';
  return new Date(iso).toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' });
}

export function formatDateTime(iso) {
  if (!iso) return '';
  return new Date(iso).toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  });
}

/** "just now", "5 min ago", "3 h ago", "2 d ago", then a date. */
export function timeAgo(iso, now = Date.now()) {
  if (!iso) return '';
  const seconds = Math.round((now - new Date(iso).getTime()) / 1000);
  if (seconds < 45) return 'just now';
  const minutes = Math.round(seconds / 60);
  if (minutes < 60) return `${minutes} min ago`;
  const hours = Math.round(minutes / 60);
  if (hours < 24) return `${hours} h ago`;
  const days = Math.round(hours / 24);
  if (days < 30) return `${days} d ago`;
  return formatDate(iso);
}

export function formatBytes(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}
