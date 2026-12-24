import { Navigate, Outlet } from 'react-router';
import type { Role } from '../shared/api/types';
import { useAuth, homeForRole } from '../features/auth';

/** Garde de route : vérifie la présence d'une session et le rôle avant d'afficher. Le back revalide tout. */
export function ProtectedRoute({ roles }: { roles: Role[] }) {
  const { user } = useAuth();
  if (!user) return <Navigate to="/connexion" replace />;
  if (!user.roles.some((r) => roles.includes(r))) return <Navigate to={homeForRole(user.roles)} replace />;
  return <Outlet />;
}
