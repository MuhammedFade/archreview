import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError, api } from '../lib/api';
import RequestDetail from '../pages/RequestDetail';
import { detail, renderAt, sheet } from './testUtils';

vi.mock('../lib/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    api: { getRequest: vi.fn(), reviewSheet: vi.fn(), transition: vi.fn(), reviewers: vi.fn().mockResolvedValue([]), uploadAttachment: vi.fn() },
  };
});
vi.mock('../lib/auth', () => ({ useAuth: () => ({ user: { id: 3, displayName: 'Jordan Lee' }, isAdmin: false }) }));
const events = { handler: null };
vi.mock('../lib/realtime', () => ({ useRequestEvents: (fn) => { events.handler = fn; } }));

beforeEach(() => {
  vi.clearAllMocks();
  api.reviewSheet.mockResolvedValue(sheet());
});

const open = () => renderAt(<RequestDetail />, { path: '/requests/:id', url: '/requests/1' });

describe('RequestDetail', () => {
  it('shows only the actions the server allows', async () => {
    api.getRequest.mockResolvedValue(detail());
    open();
    expect(await screen.findByRole('heading', { name: 'Customer survey platform' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Approve' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Reject' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Submit for review' })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument();
  });

  it('asks for a note before rejecting and sends it', async () => {
    api.getRequest.mockResolvedValue(detail());
    api.transition.mockResolvedValue(detail({ status: 'REJECTED', allowedActions: [], decisionNote: 'No SSO' }));
    open();
    await userEvent.click(await screen.findByRole('button', { name: 'Reject' }));
    const dialog = screen.getByRole('dialog', { name: 'Reject' });
    await userEvent.type(within(dialog).getByLabelText('Why is this being rejected?'), 'No SSO');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Reject' }));
    expect(api.transition).toHaveBeenCalledWith(1, 'REJECT', 'No SSO');
    expect(await screen.findByText('Rejected')).toBeInTheDocument();
    expect(screen.getByText('No SSO')).toBeInTheDocument();
  });

  it('explains why approval was refused', async () => {
    api.getRequest.mockResolvedValue(detail());
    api.transition.mockRejectedValue(new ApiError(409, {
      detail: "This request can't be approved yet.",
      reasons: ['Critical gap on AUTH-02: Is MFA enforced?'],
    }));
    open();
    await userEvent.click(await screen.findByRole('button', { name: 'Approve' }));
    await userEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Approve' }));
    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent("This request can't be approved yet.");
    expect(alert).toHaveTextContent('Critical gap on AUTH-02');
  });

  it('reloads and tells you when someone else changes the request', async () => {
    api.getRequest.mockResolvedValue(detail());
    open();
    await screen.findByRole('heading', { name: 'Customer survey platform' });
    api.getRequest.mockResolvedValue(detail({ comments: [{ id: 1, author: { displayName: 'Alex Kim' }, body: 'Hi', createdAt: '2026-06-01T12:00:00Z' }] }));
    events.handler({ requestId: 1, actorId: 2, actorName: 'Alex Kim', type: 'COMMENTED' });
    expect(await screen.findByText('Alex Kim just updated this request')).toBeInTheDocument();
    expect(await screen.findByRole('tab', { name: 'Discussion (1)' })).toBeInTheDocument();
  });

  it('ignores events caused by you or about other requests', async () => {
    api.getRequest.mockResolvedValue(detail());
    open();
    await screen.findByRole('heading', { name: 'Customer survey platform' });
    events.handler({ requestId: 1, actorId: 3, actorName: 'Jordan Lee' });
    events.handler({ requestId: 99, actorId: 2, actorName: 'Alex Kim' });
    expect(api.getRequest).toHaveBeenCalledTimes(1);
  });

  it('shows a not-found message', async () => {
    api.getRequest.mockRejectedValue(new ApiError(404, { detail: 'Request not found' }));
    open();
    expect(await screen.findByRole('alert')).toHaveTextContent('Request not found');
  });
});

describe('RequestDetail intake', () => {
  it('lays out the intake and flags risky answers for reviewers', async () => {
    api.getRequest.mockResolvedValue(detail({
      intake: {
        requirements: 'Quarterly surveys', requirementsFit: 'Has CSV export', applicationType: 'SAAS_PLATFORM',
        hostingLocation: 'Vendor cloud, EU', maintainedBy: 'BUSINESS_TEAM', technicalSummary: 'SaaS',
        userTypes: ['INTERNAL', 'CUSTOMER'], accessMethods: ['WEB_BROWSER'], dataTypes: ['CONFIDENTIAL'],
        productType: 'SAAS_SUBSCRIPTION', usesAi: true,
        ai: { model: 'Vendor sentiment model', modelTypes: ['EMBEDDED_VENDOR_FEATURE'], dataUse: 'TRAINING_OR_FINE_TUNING', sensitiveDataShared: false },
        connections: [{ source: 'CRM', destination: 'PulseDesk', protocol: 'HTTPS', port: '443', data: 'Contacts' }],
        storesData: true, storage: { storageTypes: ['STRUCTURED_DATABASE'], encryptionLevels: ['DISK_OR_VOLUME'], keyManagement: 'VENDOR_MANAGED' },
        transit: { minimumTls: 'TLS_1_2' },
      },
    }));
    open();
    expect(await screen.findByText('Has CSV export')).toBeInTheDocument();
    expect(screen.getByText('Vendor cloud, EU')).toBeInTheDocument();
    expect(screen.getByText('Customers')).toBeInTheDocument();
    expect(screen.getByRole('cell', { name: '443' })).toBeInTheDocument();
    expect(screen.getByTestId('review-flags')).toHaveTextContent('train or fine-tune');
  });

  it('explains when a request predates the intake', async () => {
    api.getRequest.mockResolvedValue(detail());
    open();
    expect(await screen.findByText(/submitted before the full review intake existed/)).toBeInTheDocument();
  });

  it("tells the submitter what's left before they can submit", async () => {
    api.getRequest.mockResolvedValue(detail({
      status: 'DRAFT', allowedActions: ['SUBMIT'], intake: {},
      intakeMissing: ['AI: say whether the solution uses AI.'],
      permissions: { canEdit: true, canDelete: true, canAssess: false, canAssign: false, canAttach: true },
    }));
    open();
    expect(await screen.findByTestId('intake-missing')).toHaveTextContent('AI: say whether the solution uses AI.');
  });
});

describe('RequestDetail diagrams', () => {
  it('refuses a file that is not a PDF, PNG or JPG before uploading it', async () => {
    api.getRequest.mockResolvedValue(detail());
    open();
    const input = await screen.findByLabelText('Upload file');
    expect(input).toHaveAttribute('accept', expect.stringContaining('.pdf'));
    expect(input.getAttribute('accept')).not.toContain('.docx');
    const user = userEvent.setup({ applyAccept: false });
    await user.upload(input, new File(['x'], 'architecture.vsdx', { type: 'application/octet-stream' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('architecture.vsdx can\'t be attached. Attach the diagram as a PDF, PNG or JPG file.');
    expect(api.uploadAttachment).not.toHaveBeenCalled();
  });

  it('uploads a PNG diagram', async () => {
    api.getRequest.mockResolvedValue(detail());
    api.uploadAttachment.mockResolvedValue({});
    open();
    const input = await screen.findByLabelText('Upload file');
    await userEvent.upload(input, new File(['png'], 'data-flow.png', { type: 'image/png' }));
    expect(api.uploadAttachment).toHaveBeenCalledWith(1, expect.objectContaining({ name: 'data-flow.png' }));
  });
});
