const BASE = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '');
const TOKEN_KEY = 'archreview.token';

let token = typeof localStorage !== 'undefined' ? localStorage.getItem(TOKEN_KEY) : null;
let onUnauthorized = () => {};

export function getToken() {
  return token;
}

export function setToken(value) {
  token = value;
  if (value) localStorage.setItem(TOKEN_KEY, value);
  else localStorage.removeItem(TOKEN_KEY);
}

export function setUnauthorizedHandler(fn) {
  onUnauthorized = fn;
}

/** An error response from the API, carrying the problem-detail fields the backend sends. */
export class ApiError extends Error {
  constructor(status, problem = {}) {
    super(problem.detail || problem.title || `Request failed (${status})`);
    this.status = status;
    this.title = problem.title;
    this.reasons = problem.reasons ?? [];
    this.fields = problem.fields ?? {};
  }
}

export async function request(path, { method = 'GET', body, formData } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  let payload;
  if (formData) {
    payload = formData;
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  let res;
  try {
    res = await fetch(`${BASE}${path}`, { method, headers, body: payload });
  } catch {
    throw new ApiError(0, { detail: "Can't reach the server. Check your connection and try again." });
  }
  if (res.status === 401 && token && !path.startsWith('/api/auth/login')) {
    onUnauthorized();
  }
  if (!res.ok) {
    let problem = {};
    try {
      problem = await res.json();
    } catch {
      /* not JSON */
    }
    throw new ApiError(res.status, problem);
  }
  if (res.status === 204) return null;
  const type = res.headers.get('content-type') ?? '';
  return type.includes('json') ? res.json() : res.blob();
}

function query(params) {
  const q = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value === undefined || value === null || value === '' || value === false) return;
    if (Array.isArray(value)) value.forEach((v) => q.append(key, v));
    else q.append(key, value);
  });
  const s = q.toString();
  return s ? `?${s}` : '';
}

export const api = {
  login: (email, password) => request('/api/auth/login', { method: 'POST', body: { email, password } }),
  register: (form) => request('/api/auth/register', { method: 'POST', body: form }),
  me: () => request('/api/auth/me'),

  dashboard: () => request('/api/dashboard'),
  listRequests: (params) => request(`/api/requests${query(params)}`),
  getRequest: (id) => request(`/api/requests/${id}`),
  createRequest: (form) => request('/api/requests', { method: 'POST', body: form }),
  updateRequest: (id, form) => request(`/api/requests/${id}`, { method: 'PUT', body: form }),
  deleteRequest: (id) => request(`/api/requests/${id}`, { method: 'DELETE' }),
  transition: (id, action, note) =>
    request(`/api/requests/${id}/transitions`, { method: 'POST', body: { action, note } }),
  assign: (id, reviewerId) => request(`/api/requests/${id}/assign`, { method: 'POST', body: { reviewerId } }),
  comment: (id, body) => request(`/api/requests/${id}/comments`, { method: 'POST', body: { body } }),

  assistantStatus: () => request('/api/assistant/status'),
  assistantChat: (messages, draft) => request('/api/assistant/chat', { method: 'POST', body: { messages, draft } }),

  listSolutions: (params) => request(`/api/solutions${query(params)}`),
  getSolution: (id) => request(`/api/solutions/${id}`),

  reviewSheet: (id) => request(`/api/requests/${id}/review`),
  recordFinding: (id, itemId, result, comment) =>
    request(`/api/requests/${id}/review/findings/${itemId}`, { method: 'PUT', body: { result, comment } }),

  uploadAttachment: (id, file) => {
    const formData = new FormData();
    formData.append('file', file);
    return request(`/api/requests/${id}/attachments`, { method: 'POST', formData });
  },
  downloadAttachment: (id, attachmentId) => request(`/api/requests/${id}/attachments/${attachmentId}`),
  deleteAttachment: (id, attachmentId) =>
    request(`/api/requests/${id}/attachments/${attachmentId}`, { method: 'DELETE' }),

  checklist: (includeInactive = false) => request(`/api/checklist${query({ includeInactive })}`),
  createChecklistItem: (form) => request('/api/checklist', { method: 'POST', body: form }),
  updateChecklistItem: (id, form) => request(`/api/checklist/${id}`, { method: 'PUT', body: form }),

  users: () => request('/api/users'),
  reviewers: () => request('/api/users/reviewers'),
  changeRole: (id, role) => request(`/api/users/${id}/role`, { method: 'PUT', body: { role } }),
};

export function saveBlob(blob, filename) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
