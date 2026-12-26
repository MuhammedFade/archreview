import { Navigate, Route, Routes, useLocation } from 'react-router';
import Layout from './components/Layout';
import { Spinner } from './components/ui';
import { useAuth } from './lib/auth';
import { RealtimeProvider } from './lib/realtime';
import ChecklistAdmin from './pages/admin/ChecklistAdmin';
import UsersAdmin from './pages/admin/UsersAdmin';
import Dashboard from './pages/Dashboard';
import Login from './pages/Login';
import Register from './pages/Register';
import RequestDetail from './pages/RequestDetail';
import RequestForm from './pages/RequestForm';
import RequestList from './pages/RequestList';
import SolutionDetail from './pages/SolutionDetail';
import Solutions from './pages/Solutions';

function RequireAuth({ children, admin = false }) {
  const { user, loading, isAdmin } = useAuth();
  const location = useLocation();
  if (loading) return <Spinner />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (admin && !isAdmin) return <Navigate to="/" replace />;
  return children;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route
        element={
          <RequireAuth>
            <RealtimeProvider>
              <Layout />
            </RealtimeProvider>
          </RequireAuth>
        }
      >
        <Route index element={<Dashboard />} />
        <Route path="requests" element={<RequestList />} />
        <Route path="requests/new" element={<RequestForm />} />
        <Route path="requests/:id" element={<RequestDetail />} />
        <Route path="requests/:id/edit" element={<RequestForm />} />
        <Route path="solutions" element={<Solutions />} />
        <Route path="solutions/:id" element={<SolutionDetail />} />
        <Route path="admin/checklist" element={<RequireAuth admin><ChecklistAdmin /></RequireAuth>} />
        <Route path="admin/users" element={<RequireAuth admin><UsersAdmin /></RequireAuth>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
