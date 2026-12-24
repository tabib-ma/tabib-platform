/* eslint-disable react-refresh/only-export-components -- table de routage : exporte l'objet router, pas uniquement des composants. */
import { lazy, Suspense, type ReactNode } from 'react';
import { createBrowserRouter, Navigate } from 'react-router';
import { ErrorBoundary } from './ErrorBoundary';
import { NotFound } from './NotFound';
import { ProtectedRoute } from './ProtectedRoute';
import { AdminLayout, DoctorLayout, PatientLayout, PublicLayout } from './layouts';
import { LandingPage } from './LandingPage';
import { Spinner } from '../shared/ui';
import { LoginPage, RegisterPage, MfaVerifyPage } from '../features/auth';
import { DoctorsPage, DoctorDetailPage } from '../features/doctors/pages';
import { MyAppointmentsPage, PatientHome, ConsultationRoomPage } from '../features/appointments/pages';
import { AssistantPage } from '../features/assistant/AssistantPage';

// Espaces métier chargés à la demande.
const DoctorRequestsPage = lazy(() => import('../features/doctor-space/pages').then((m) => ({ default: m.DoctorRequestsPage })));
const DoctorAgendaPage = lazy(() => import('../features/doctor-space/pages').then((m) => ({ default: m.DoctorAgendaPage })));
const DoctorProfilePage = lazy(() => import('../features/doctor-space/pages').then((m) => ({ default: m.DoctorProfilePage })));
const AdminStatsPage = lazy(() => import('../features/admin/pages').then((m) => ({ default: m.AdminStatsPage })));
const AdminVerificationPage = lazy(() => import('../features/admin/pages').then((m) => ({ default: m.AdminVerificationPage })));
const AdminAccountsPage = lazy(() => import('../features/admin/pages').then((m) => ({ default: m.AdminAccountsPage })));
const AdminSpecialtiesPage = lazy(() => import('../features/admin/pages').then((m) => ({ default: m.AdminSpecialtiesPage })));

function Screen({ children }: { children: ReactNode }) {
  return (
    <ErrorBoundary>
      <Suspense fallback={<Spinner />}>{children}</Suspense>
    </ErrorBoundary>
  );
}

export const router = createBrowserRouter([
  {
    element: <PublicLayout />,
    children: [{ index: true, element: <Screen><LandingPage /></Screen> }],
  },
  { path: '/connexion', element: <Screen><LoginPage /></Screen> },
  { path: '/inscription', element: <Screen><RegisterPage /></Screen> },
  { path: '/mfa', element: <Screen><MfaVerifyPage /></Screen> },

  {
    element: <ProtectedRoute roles={['PATIENT', 'DOCTOR']} />,
    children: [{ path: '/consultation/:id', element: <Screen><ConsultationRoomPage /></Screen> }],
  },

  {
    path: '/app',
    element: <ProtectedRoute roles={['PATIENT']} />,
    children: [
      {
        element: <PatientLayout />,
        children: [
          { index: true, element: <Screen><PatientHome /></Screen> },
          { path: 'assistant', element: <Screen><AssistantPage /></Screen> },
          { path: 'medecins', element: <Screen><DoctorsPage /></Screen> },
          { path: 'medecins/:id', element: <Screen><DoctorDetailPage /></Screen> },
          { path: 'rendez-vous', element: <Screen><MyAppointmentsPage /></Screen> },
        ],
      },
    ],
  },

  {
    path: '/medecin',
    element: <ProtectedRoute roles={['DOCTOR']} />,
    children: [
      {
        element: <DoctorLayout />,
        children: [
          { index: true, element: <Screen><DoctorRequestsPage /></Screen> },
          { path: 'agenda', element: <Screen><DoctorAgendaPage /></Screen> },
          { path: 'profil', element: <Screen><DoctorProfilePage /></Screen> },
        ],
      },
    ],
  },

  {
    path: '/admin',
    element: <ProtectedRoute roles={['ADMIN']} />,
    children: [
      {
        element: <AdminLayout />,
        children: [
          { index: true, element: <Screen><AdminStatsPage /></Screen> },
          { path: 'verification', element: <Screen><AdminVerificationPage /></Screen> },
          { path: 'comptes', element: <Screen><AdminAccountsPage /></Screen> },
          { path: 'specialites', element: <Screen><AdminSpecialtiesPage /></Screen> },
        ],
      },
    ],
  },

  // Lien des emails de rendez-vous ; ProtectedRoute renvoie ensuite chaque rôle vers son espace.
  { path: '/rendez-vous/:id', element: <Navigate to="/app/rendez-vous" replace /> },

  { path: '*', element: <NotFound /> },
]);
