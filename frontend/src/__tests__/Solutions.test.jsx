import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError, api } from '../lib/api';
import SolutionDetail from '../pages/SolutionDetail';
import Solutions from '../pages/Solutions';
import { renderAt } from './testUtils';

vi.mock('../lib/api', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, api: { listSolutions: vi.fn(), getSolution: vi.fn() } };
});

const summary = {
  id: 1, title: 'Team wiki', vendor: 'BookStack', purpose: 'Runbooks in one place', productType: 'OPEN_SOURCE',
  applicationType: 'WEB_APPLICATION', hostingModel: 'SELF_HOSTED_CLOUD', dataClassification: 'INTERNAL', usesAi: false,
  userTypes: ['INTERNAL'], accessMethods: ['VPN_ONLY'], dataTypes: ['INTERNAL'], riskLevel: 'LOW', approvedAt: '2026-12-01T12:00:00Z',
};

beforeEach(() => vi.clearAllMocks());

describe('Solutions', () => {
  it('lists approved solutions and filters by product type', async () => {
    api.listSolutions.mockResolvedValue([summary]);
    renderAt(<Solutions />, { path: '/solutions', url: '/solutions' });
    expect(await screen.findByRole('link', { name: 'Team wiki' })).toHaveAttribute('href', '/solutions/1');
    expect(screen.getByText('Up to Internal data')).toBeInTheDocument();
    await userEvent.click(within(screen.getByRole('group', { name: 'Product type' })).getByRole('button', { name: 'Open source' }));
    expect(api.listSolutions).toHaveBeenLastCalledWith(expect.objectContaining({ productType: ['OPEN_SOURCE'] }));
  });

  it('says so when nothing matches', async () => {
    api.listSolutions.mockResolvedValue([]);
    renderAt(<Solutions />, { path: '/solutions', url: '/solutions?usesAi=true' });
    expect(await screen.findByText('No approved solutions match')).toBeInTheDocument();
    expect(api.listSolutions).toHaveBeenCalledWith(expect.objectContaining({ usesAi: 'true' }));
  });
});

describe('SolutionDetail', () => {
  it('shows the solution and its conditions of approval', async () => {
    api.getSolution.mockResolvedValue({
      summary: { ...summary, usesAi: true }, requirements: 'Search and SSO', requirementsFit: 'Has OIDC', assumptions: null,
      hostingLocation: 'Our AWS account', maintainedBy: 'INTERNAL_IT', technicalSummary: 'One container',
      authModel: 'SSO_OIDC', integrations: null, ai: { model: 'Open model', modelTypes: ['SELF_HOSTED_OPEN_MODEL'], dataUse: 'PROCESSING_ONLY' },
      approvalNote: 'Internal runbooks only', requestedBy: 'Alex Kim', approvedBy: 'Jordan Lee',
    });
    renderAt(<SolutionDetail />, { path: '/solutions/:id', url: '/solutions/1' });
    expect(await screen.findByRole('heading', { name: 'Team wiki' })).toBeInTheDocument();
    expect(screen.getByText('Internal runbooks only')).toBeInTheDocument();
    expect(screen.getByText('Has OIDC')).toBeInTheDocument();
    expect(screen.getByText('Processing only, never used for training')).toBeInTheDocument();
  });

  it('shows an error for something that is not approved', async () => {
    api.getSolution.mockRejectedValue(new ApiError(404, { detail: 'Approved solution not found' }));
    renderAt(<SolutionDetail />, { path: '/solutions/:id', url: '/solutions/7' });
    expect(await screen.findByText('Approved solution not found')).toBeInTheDocument();
  });
});
