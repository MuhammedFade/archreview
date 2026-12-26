import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '../lib/api';
import RequestForm from '../pages/RequestForm';
import { renderAt } from './testUtils';

vi.mock('../lib/api', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, api: { createRequest: vi.fn(), getRequest: vi.fn(), updateRequest: vi.fn(), assistantStatus: vi.fn().mockResolvedValue({ enabled: false }) } };
});

beforeEach(() => vi.clearAllMocks());

const open = () => renderAt(<RequestForm />, { path: '/requests/new', url: '/requests/new' });
const group = (name) => screen.getByRole('group', { name });

async function fillBasics() {
  await userEvent.type(screen.getByLabelText(/What are you adopting/), 'Support chatbot');
  await userEvent.type(screen.getByLabelText(/Vendor or product/), 'HelpBot');
  await userEvent.type(screen.getByLabelText(/Business problem/), 'Agents spend hours on repeat questions.');
}

describe('RequestForm', () => {
  it('shows the AI follow-up questions only after answering yes', async () => {
    open();
    expect(screen.queryByLabelText(/Which model or AI service/)).not.toBeInTheDocument();
    await userEvent.click(within(group('Does the solution use AI or machine learning?')).getByRole('button', { name: 'Yes' }));
    expect(screen.getByLabelText(/Which model or AI service/)).toBeInTheDocument();
    expect(group('How is our data used?')).toBeInTheDocument();
    expect(screen.queryByLabelText(/What sensitive data/)).not.toBeInTheDocument();
    await userEvent.click(within(group('Will sensitive data be sent to the model?')).getByRole('button', { name: 'Yes' }));
    expect(screen.getByLabelText(/What sensitive data/)).toBeInTheDocument();
  });

  it('asks only for storage encryption when data is stored', async () => {
    open();
    expect(screen.queryByRole('group', { name: 'Type of storage' })).not.toBeInTheDocument();
    await userEvent.click(within(group('Does the solution store data?')).getByRole('button', { name: 'Yes' }));
    expect(group('Type of storage')).toBeInTheDocument();
    expect(group('How stored data is encrypted')).toBeInTheDocument();
    expect(screen.getByLabelText(/Minimum TLS version/)).toBeInTheDocument();
  });

  it('needs the data types before saving', async () => {
    open();
    await fillBasics();
    await userEvent.click(screen.getByRole('button', { name: 'Save draft' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Pick the types of data');
    expect(api.createRequest).not.toHaveBeenCalled();
  });

  it('saves the intake with the classification the data types imply', async () => {
    api.createRequest.mockResolvedValue({ id: 9 });
    open();
    await fillBasics();
    await userEvent.click(within(group('User types')).getByRole('button', { name: 'Customers' }));
    await userEvent.click(within(group('Types of data')).getByRole('button', { name: 'Internal' }));
    await userEvent.click(within(group('Types of data')).getByRole('button', { name: 'Personal data (PII)' }));
    expect(screen.getByText(/This makes the request Confidential/)).toBeInTheDocument();
    await userEvent.click(within(group('Product type')).getByRole('button', { name: 'SaaS subscription' }));
    await userEvent.click(screen.getByRole('button', { name: 'Add connection' }));
    await userEvent.type(screen.getByLabelText('Connection 1 from'), 'Website');
    await userEvent.type(screen.getByLabelText('Connection 1 protocol'), 'HTTPS');
    await userEvent.click(screen.getByRole('button', { name: 'Save draft' }));

    const body = api.createRequest.mock.calls[0][0];
    expect(body.dataClassification).toBe('CONFIDENTIAL');
    expect(body.intake.userTypes).toEqual(['CUSTOMER']);
    expect(body.intake.dataTypes).toEqual(['INTERNAL', 'PERSONAL_DATA']);
    expect(body.intake.productType).toBe('SAAS_SUBSCRIPTION');
    expect(body.intake.connections).toEqual([{ source: 'Website', destination: null, protocol: 'HTTPS', port: null, data: null }]);
    expect(body.intake.ai).toBeNull();
    expect(await screen.findByText('Navigated away')).toBeInTheDocument();
  });

  it('shows the diagram tips', () => {
    open();
    expect(screen.getByText('What a good diagram shows')).toBeInTheDocument();
    expect(screen.getByText(/protocol and port/)).toBeInTheDocument();
  });
});
