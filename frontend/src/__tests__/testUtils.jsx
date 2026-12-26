import { render } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';

/** Renders a page inside a router at the given URL. */
export function renderAt(element, { path = '/', url = '/' } = {}) {
  return render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path={path} element={element} />
        <Route path="*" element={<div>Navigated away</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

export function sheet(overrides = {}) {
  return {
    requestId: 1,
    items: [
      { item: { id: 11, code: 'AUTH-01', category: 'AUTHENTICATION', question: 'Does it support SSO?', weight: 5, critical: true, active: true }, result: 'PASS', comment: null },
      { item: { id: 12, code: 'NET-01', category: 'NETWORK', question: 'Is it segmented?', weight: 4, critical: false, active: true }, result: null, comment: null },
    ],
    categories: [
      { category: 'AUTHENTICATION', total: 1, assessed: 1, gaps: 0 },
      { category: 'NETWORK', total: 1, assessed: 0, gaps: 0 },
    ],
    riskScore: 0,
    riskLevel: 'LOW',
    assessedCount: 1,
    totalCount: 2,
    gapCount: 0,
    criticalGap: false,
    approvalBlockers: ['1 checklist item has not been assessed.'],
    canAssess: true,
    ...overrides,
  };
}

export function detail(overrides = {}) {
  return {
    id: 1,
    title: 'Customer survey platform',
    vendor: 'PulseDesk',
    purpose: 'Run surveys',
    dataClassification: 'CONFIDENTIAL',
    hostingModel: 'SAAS',
    authModel: 'SSO_SAML',
    integrations: 'CRM',
    expectedUsers: 25,
    intake: null,
    intakeMissing: [],
    status: 'IN_REVIEW',
    riskScore: 0,
    riskLevel: 'LOW',
    decisionNote: null,
    submitter: { id: 2, displayName: 'Alex Kim', role: 'SUBMITTER' },
    reviewer: { id: 3, displayName: 'Jordan Lee', role: 'REVIEWER' },
    createdAt: '2026-06-01T12:00:00Z',
    updatedAt: '2026-06-01T12:00:00Z',
    submittedAt: '2026-06-01T12:00:00Z',
    decidedAt: null,
    version: 3,
    allowedActions: ['REQUEST_CHANGES', 'APPROVE', 'REJECT'],
    permissions: { canEdit: false, canDelete: false, canAssess: true, canAssign: false, canAttach: true },
    attachments: [],
    comments: [],
    history: [],
    ...overrides,
  };
}
