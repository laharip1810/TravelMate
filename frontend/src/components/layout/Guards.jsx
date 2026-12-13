import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { Loading } from '../ui/primitives';

export function ProtectedRoute({ children }) {
  const { ready, isAuthenticated } = useAuth();
  const location = useLocation();
  if (!ready) return <Loading label="Preparing your travel space…" />;
  if (!isAuthenticated) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  return children;
}

export function AdminRoute({ children }) {
  const { ready, isAuthenticated, isAdmin } = useAuth();
  if (!ready) return <Loading />;
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  if (!isAdmin) return <Navigate to="/app" replace />;
  return children;
}

export function GuestOnly({ children }) {
  const { ready, isAuthenticated } = useAuth();
  if (!ready) return <Loading />;
  if (isAuthenticated) return <Navigate to="/app" replace />;
  return children;
}
