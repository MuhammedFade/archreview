import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import AssistantPanel from '../components/AssistantPanel';
import { ApiError, api } from '../lib/api';

vi.mock('../lib/api', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, api: { assistantStatus: vi.fn(), assistantChat: vi.fn() } };
});

beforeEach(() => vi.clearAllMocks());

describe('AssistantPanel', () => {
  it('stays hidden when the server has no assistant', async () => {
    api.assistantStatus.mockResolvedValue({ enabled: false });
    const { container } = render(<AssistantPanel getDraft={() => ({})} />);
    await vi.waitFor(() => expect(api.assistantStatus).toHaveBeenCalled());
    expect(container).toBeEmptyDOMElement();
  });

  it('sends the question with the draft and shows the answer', async () => {
    api.assistantStatus.mockResolvedValue({ enabled: true, provider: 'api.groq.com', model: 'm', remainingToday: 20 });
    api.assistantChat.mockResolvedValue({ reply: 'Add the hosting region.', remainingToday: 19 });
    render(<AssistantPanel getDraft={() => ({ title: 'Survey tool' })} />);
    await userEvent.click(await screen.findByRole('button', { name: 'Ask the assistant' }));
    expect(screen.getByText(/sent to api.groq.com/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: "What's still missing before I can submit?" }));
    expect(api.assistantChat).toHaveBeenCalledWith(
      [{ role: 'user', content: "What's still missing before I can submit?" }], { title: 'Survey tool' });
    expect(await screen.findByText('Add the hosting region.')).toBeInTheDocument();
    expect(screen.getByText('19 questions left today')).toBeInTheDocument();
  });

  it('keeps the question and explains when the limit is reached', async () => {
    api.assistantStatus.mockResolvedValue({ enabled: true, provider: 'api.groq.com', remainingToday: 1 });
    api.assistantChat.mockRejectedValue(new ApiError(429, { detail: 'The free assistant has reached its limit for now.' }));
    render(<AssistantPanel getDraft={() => ({})} />);
    await userEvent.click(await screen.findByRole('button', { name: 'Ask the assistant' }));
    await userEvent.type(screen.getByLabelText('Ask the assistant'), 'Is TLS 1.2 enough?');
    await userEvent.click(screen.getByRole('button', { name: 'Send' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('reached its limit');
    expect(screen.getByLabelText('Ask the assistant')).toHaveValue('Is TLS 1.2 enough?');
  });
});
