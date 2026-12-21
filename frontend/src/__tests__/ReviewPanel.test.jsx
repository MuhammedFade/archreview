import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import ReviewPanel from '../components/ReviewPanel';
import { api } from '../lib/api';
import { sheet } from './testUtils';

vi.mock('../lib/api', () => ({ api: { recordFinding: vi.fn() } }));

describe('ReviewPanel', () => {
  it('records a gap with the reviewer note and shows the new score', async () => {
    const updated = sheet({ riskScore: 44, riskLevel: 'MEDIUM', gapCount: 1 });
    api.recordFinding.mockResolvedValue(updated);
    const onChange = vi.fn();
    render(<ReviewPanel requestId={1} sheet={sheet()} onChange={onChange} />);

    await userEvent.type(screen.getByLabelText('Note for NET-01'), 'Admin UI is internet-facing');
    await userEvent.click(screen.getByRole('group', { name: 'Result for NET-01' }).querySelector('button:nth-child(2)'));

    expect(api.recordFinding).toHaveBeenCalledWith(1, 12, 'GAP', 'Admin UI is internet-facing');
    expect(onChange).toHaveBeenCalledWith(updated);
  });

  it('marks the current result and lists what blocks approval', () => {
    render(<ReviewPanel requestId={1} sheet={sheet()} onChange={() => {}} />);
    const pass = screen.getByRole('group', { name: 'Result for AUTH-01' }).querySelector('[aria-pressed="true"]');
    expect(pass).toHaveTextContent('Pass');
    expect(screen.getByText('1 checklist item has not been assessed.')).toBeInTheDocument();
    expect(screen.getByText('Critical: a gap blocks approval')).toBeInTheDocument();
  });

  it('is read-only for people who cannot assess', () => {
    render(<ReviewPanel requestId={1} sheet={sheet({ canAssess: false })} onChange={() => {}} />);
    expect(screen.queryByRole('group', { name: 'Result for AUTH-01' })).not.toBeInTheDocument();
    expect(screen.getByText('Not assessed')).toBeInTheDocument();
  });

  it('shows the error when saving fails', async () => {
    api.recordFinding.mockRejectedValue(new Error('Findings can only be recorded while the request is in review.'));
    render(<ReviewPanel requestId={1} sheet={sheet()} onChange={() => {}} />);
    await userEvent.click(screen.getByRole('group', { name: 'Result for NET-01' }).querySelector('button'));
    expect(await screen.findByRole('alert')).toHaveTextContent('only be recorded while the request is in review');
  });
});
