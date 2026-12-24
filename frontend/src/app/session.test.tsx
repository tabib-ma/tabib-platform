import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { fireEvent } from '@testing-library/dom';
import { tokenStore } from '../shared/api';
import { AppProviders } from './providers';
import { MyAppointmentsPage } from '../features/appointments/pages';
import { DoctorProfilePage } from '../features/doctor-space/pages';
import { useAuth } from '../features/auth';
import { ProtectedRoute } from './ProtectedRoute';
import { MemoryRouter, Route, Routes } from 'react-router';

type Reply = { status: number; body?: unknown };
const USER = { id: 'u1', email: 'p@example.com', firstName: 'Test', lastName: 'Un', roles: ['PATIENT', 'DOCTOR'], status: 'ACTIVE' };
const APPOINTMENT = { id: 'a1', patientId: 'u1', doctorId: 'd1', doctorName: null, startAt: '2027-01-15T09:30:00Z', endAt: '2027-01-15T10:00:00Z', status: 'CONFIRMED' };
let replies: Record<string, Reply>;

function SignOut() {
  const { logout } = useAuth();
  return <button onClick={() => void logout()}>Sortir</button>;
}

function show(page: React.ReactNode) {
  render(
    <AppProviders>
      <MemoryRouter initialEntries={['/espace']}>
        <SignOut />
        <Routes>
          <Route path="/connexion" element={<p>Page de connexion</p>} />
          <Route element={<ProtectedRoute roles={['PATIENT']} />}>
            <Route path="/espace" element={page} />
          </Route>
        </Routes>
      </MemoryRouter>
    </AppProviders>,
  );
}

beforeEach(() => {
  replies = {
    'POST /api/auth/refresh': { status: 200, body: { accessToken: 'jeton' } },
    'GET /api/auth/me': { status: 200, body: USER },
    'POST /api/auth/logout': { status: 204 },
    'GET /api/appointments/me': { status: 200, body: { content: [APPOINTMENT], page: 0, size: 20, totalElements: 1 } },
    'GET /api/doctors/d1': { status: 200, body: { id: 'd1', displayName: 'Dr Exemple' } },
  };
  vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
    const reply = replies[`${init?.method ?? 'GET'} ${url.split('?')[0]}`] ?? { status: 503, body: { code: 'COMMON_SERVICE_UNAVAILABLE' } };
    return new Response(reply.body === undefined ? null : JSON.stringify(reply.body), { status: reply.status });
  }));
});

afterEach(async () => {
  // Le cache vit aussi longtemps que l'application : se déconnecter le vide entre deux tests.
  fireEvent.click(screen.getByText('Sortir'));
  await screen.findByText('Page de connexion');
  cleanup();
  tokenStore.clear();
  vi.unstubAllGlobals();
});

describe('session et erreurs', () => {
  it('garde la session après un rechargement et affiche le nom du médecin', async () => {
    show(<MyAppointmentsPage />);
    expect(await screen.findByText('Dr Exemple')).toBeInTheDocument();
  });

  it('renvoie à la connexion sans session valide', async () => {
    replies['POST /api/auth/refresh'] = { status: 401 };
    show(<MyAppointmentsPage />);
    expect(await screen.findByText('Page de connexion')).toBeInTheDocument();
  });

  it('ne montre pas les données du compte précédent après une déconnexion', async () => {
    show(<MyAppointmentsPage />);
    await screen.findByText('Dr Exemple');
    fireEvent.click(screen.getByText('Sortir'));
    await screen.findByText('Page de connexion');
    cleanup();
    replies['GET /api/appointments/me'] = { status: 200, body: { content: [], page: 0, size: 20, totalElements: 0 } };
    show(<MyAppointmentsPage />);
    expect(await screen.findByText(/pas encore de rendez-vous/)).toBeInTheDocument();
  });

  it("affiche le refus d'une annulation", async () => {
    replies['PATCH /api/appointments/a1/cancel'] = { status: 409, body: { code: 'APPT_CANCELLATION_TOO_LATE' } };
    show(<MyAppointmentsPage />);
    fireEvent.click(await screen.findByText('Annuler'));
    fireEvent.click(await screen.findByText("Confirmer l'annulation"));
    expect(await screen.findByText(/Annulation trop tardive/)).toBeInTheDocument();
  });

  it("ne propose pas d'enregistrer un horaire qui n'a pas été chargé", async () => {
    show(<DoctorProfilePage />);
    expect(await screen.findByText("Votre horaire n'a pas pu être chargé.")).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByText("Enregistrer l'horaire")).not.toBeInTheDocument());
  });
});
