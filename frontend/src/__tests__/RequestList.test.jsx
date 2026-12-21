import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '../lib/api';
import RequestList from '../pages/RequestList';
import { renderAt } from './testUtils';

vi.mock('../lib/api', () => ({ api: { listRequests: vi.fn() } }));
vi.mock('../lib/auth', () => ({ useAuth: () => ({ isStaff: true }) }));
vi.mock('../lib/realtime', () => ({ useRequestEvents: () => {} }));

const page = (items) => ({ items, page: 0, size: 15, totalItems: items.length, totalPages: 1 });
const row = (id, title, status, riskLevel = null) => ({
  id, title, vendor: 'Vendor', status, riskLevel, riskScore: riskLevel ? 60 : null,
  submitter: { displayName: 'Alex Kim' }, reviewer: null, updatedAt: new Date().toISOString(),
});

beforeEach(() => {
  vi.clearAllMocks();
});

describe('RequestList', () => {
  it('lists requests with their status and risk', async () => {
    api.listRequests.mockResolvedValue(page([row(1, 'Survey tool', 'IN_REVIEW', 'HIGH'), row(2, 'Wiki', 'DRAFT')]));
    renderAt(<RequestList />);
    expect(await screen.findByRole('link', { name: 'Survey tool' })).toHaveAttribute('href', '/requests/1');
    expect(screen.getAllByText('In review').length).toBeGreaterThan(0);
    expect(screen.getByTitle('Risk score 60 of 100')).toHaveTextContent('High');
    expect(screen.getByText('Not scored')).toBeInTheDocument();
  });

  it('reads filters from the URL and sends them to the API', async () => {
    api.listRequests.mockResolvedValue(page([]));
    renderAt(<RequestList />, { url: '/?status=APPROVED&risk=LOW&q=pay' });
    await screen.findByText('No requests match these filters');
    expect(api.listRequests).toHaveBeenCalledWith(expect.objectContaining({
      status: ['APPROVED'], risk: ['LOW'], q: 'pay', sort: 'updatedAt', dir: 'desc', page: 0,
    }));
    expect(screen.getByRole('button', { name: 'Approved' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('refetches when a status chip is toggled', async () => {
    api.listRequests.mockResolvedValue(page([]));
    renderAt(<RequestList />);
    await screen.findByText('No requests yet');
    await userEvent.click(screen.getByRole('button', { name: 'Changes requested' }));
    await waitFor(() =>
      expect(api.listRequests).toHaveBeenLastCalledWith(expect.objectContaining({ status: ['CHANGES_REQUESTED'] })),
    );
  });
});
