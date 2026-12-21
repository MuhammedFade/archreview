import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import Login from '../pages/Login';
import { renderAt } from './testUtils';

const login = vi.fn();
vi.mock('../lib/auth', () => ({ useAuth: () => ({ login }) }));

beforeEach(() => {
  login.mockReset();
});

describe('Login', () => {
  it('signs in with the typed credentials and leaves the page', async () => {
    login.mockResolvedValue({ id: 1 });
    renderAt(<Login />, { path: '/login', url: '/login' });
    await userEvent.type(screen.getByLabelText('Email'), 'alex@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'secret123');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(login).toHaveBeenCalledWith('alex@example.com', 'secret123');
    expect(await screen.findByText('Navigated away')).toBeInTheDocument();
  });

  it('shows the server error when sign-in fails', async () => {
    login.mockImplementation(async () => {
      throw new Error('Email or password is incorrect.');
    });
    renderAt(<Login />, { path: '/login', url: '/login' });
    await userEvent.type(screen.getByLabelText('Email'), 'alex@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'wrong');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Email or password is incorrect.');
  });

  it('offers one-click demo accounts', async () => {
    login.mockResolvedValue({ id: 2 });
    renderAt(<Login />, { path: '/login', url: '/login' });
    await userEvent.click(screen.getByRole('button', { name: /Reviewer/ }));
    expect(login).toHaveBeenCalledWith('jordan@example.com', 'Demo123!');
  });
});
