import { NavLink, Outlet, useNavigate } from 'react-router';
import { useAuth } from '../lib/auth';
import { ROLE_LABELS } from '../lib/format';
import { useRealtimeStatus } from '../lib/realtime';

function Item({ to, children, end }) {
  return (
    <NavLink
      to={to}
      end={end}
      className={({ isActive }) =>
        `block border-l-2 px-3 py-1.5 text-sm transition ${
          isActive
            ? 'border-brand-700 font-semibold text-stone-900'
            : 'border-transparent text-stone-600 hover:border-stone-300 hover:text-stone-900'
        }`
      }
    >
      {children}
    </NavLink>
  );
}

export default function Layout() {
  const { user, logout, isAdmin } = useAuth();
  const live = useRealtimeStatus();
  const navigate = useNavigate();

  return (
    <div className="min-h-screen lg:flex">
      <aside className="border-b border-stone-200 bg-white lg:fixed lg:inset-y-0 lg:w-60 lg:border-b-0 lg:border-r lg:bg-stone-50">
        <div className="flex items-center gap-2 px-5 py-5">
          <img src="/favicon.svg" alt="" className="h-7 w-7" />
          <span className="text-lg font-bold tracking-tight">ArchReview</span>
        </div>
        <nav className="flex gap-1 overflow-x-auto px-3 pb-3 lg:block lg:space-y-1" aria-label="Main">
          <Item to="/" end>Dashboard</Item>
          <Item to="/requests">Requests</Item>
          <Item to="/requests/new">New request</Item>
          <Item to="/solutions">Approved solutions</Item>
          {isAdmin && (
            <>
              <p className="hidden px-3 pb-1 pt-5 text-xs font-semibold uppercase tracking-wide text-stone-400 lg:block">
                Admin
              </p>
              <Item to="/admin/checklist">Checklist</Item>
              <Item to="/admin/users">Users</Item>
            </>
          )}
        </nav>
      </aside>

      <div className="flex-1 lg:pl-60">
        <header className="flex items-center justify-end gap-4 border-b border-stone-200 bg-white px-6 py-3">
          <span
            className={`flex items-center gap-1.5 text-xs ${live ? 'text-emerald-700' : 'text-stone-400'}`}
            title={live ? 'Changes from other people appear as they happen' : 'Live updates are reconnecting'}
          >
            <span className={`h-2 w-2 rounded-full ${live ? 'bg-emerald-500' : 'bg-stone-300'}`} />
            {live ? 'Live' : 'Offline'}
          </span>
          <div className="text-right text-sm">
            <p className="font-medium text-stone-800">{user.displayName}</p>
            <p className="text-xs text-stone-500">{ROLE_LABELS[user.role]}</p>
          </div>
          <button
            type="button"
            className="btn-ghost"
            onClick={() => {
              logout();
              navigate('/login');
            }}
          >
            Sign out
          </button>
        </header>
        <main className="mx-auto max-w-6xl px-6 py-8">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
