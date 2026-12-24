import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { tokenStore } from '../shared/api';
import { AppProviders } from './providers';
import { LandingPage } from './LandingPage';
import { PublicLayout } from './layouts';
import { ProtectedRoute } from './ProtectedRoute';
import { LoginPage, useAuth } from '../features/auth';
import { ConsultationRoomPage, MyAppointmentsPage } from '../features/appointments/pages';
import { AssistantPage } from '../features/assistant/AssistantPage';
import { DoctorAgendaPage, DoctorRequestsPage } from '../features/doctor-space/pages';
import { DoctorDetailPage } from '../features/doctors/pages';

type Reply = { status: number; body?: unknown };
const USER = { id: 'u1', email: 'p@example.com', firstName: 'Test', lastName: 'Un', roles: ['PATIENT', 'DOCTOR'], status: 'ACTIVE' };
const APPOINTMENT = { id: 'a1', patientId: 'u1', doctorId: 'd1', doctorName: 'Dr Exemple', startAt: '2026-06-15T09:30:00Z', endAt: '2026-06-15T10:00:00Z', status: 'PENDING' };
const DOCTOR = { id: 'd1', displayName: 'Dr Exemple', specialties: [], consultationMode: 'VIDEO', slotDurationMinutes: 30, bio: null };
const LIST = 'GET /api/appointments/me';
let replies: Record<string, Reply>;
let calls: string[];
const count = (key: string) => calls.filter((c) => c === key).length;
const page = (...content: unknown[]) => ({ status: 200, body: { content, page: 0, size: 20, totalElements: content.length } });

function SignOut() {
  const { logout } = useAuth();
  return <button onClick={() => void logout()}>Sortir</button>;
}

function show(element: React.ReactNode) {
  render(
    <AppProviders>
      <MemoryRouter initialEntries={['/espace/a1']}>
        <SignOut />
        <Routes>
          <Route path="/connexion" element={<LoginPage />} />
          <Route element={<ProtectedRoute roles={['PATIENT']} />}>
            <Route path="/espace/:id" element={element} />
          </Route>
          <Route path="*" element={<p>Ailleurs</p>} />
        </Routes>
      </MemoryRouter>
    </AppProviders>,
  );
}

function showLanding() {
  render(<AppProviders><MemoryRouter><SignOut /><PublicLayout><LandingPage /></PublicLayout></MemoryRouter></AppProviders>);
}

function setVisibility(state: 'visible' | 'hidden') {
  Object.defineProperty(document, 'visibilityState', { value: state, configurable: true });
  act(() => void window.dispatchEvent(new Event('visibilitychange')));
}

const wait = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true });
  calls = [];
  replies = {
    'POST /api/auth/refresh': { status: 200, body: { accessToken: 'jeton' } },
    'GET /api/auth/me': { status: 200, body: USER },
    'POST /api/auth/logout': { status: 204 },
    [LIST]: page(APPOINTMENT),
    'GET /api/appointments/a1': { status: 200, body: APPOINTMENT },
    'GET /api/doctors/a1': { status: 200, body: DOCTOR },
    'GET /api/doctors/a1/slots': { status: 200, body: { slots: [{ startAt: '2026-06-15T09:30:00Z', endAt: '2026-06-15T10:00:00Z' }] } },
    'GET /api/doctors/a1/booked-slots': { status: 200, body: { slots: [] } },
  };
  vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
    const key = `${init?.method ?? 'GET'} ${url.split('?')[0]}`;
    calls.push(key);
    const reply = replies[key] ?? { status: 503, body: { code: 'COMMON_SERVICE_UNAVAILABLE' } };
    return new Response(reply.body === undefined ? null : JSON.stringify(reply.body), { status: reply.status });
  }));
});

afterEach(async () => {
  setVisibility('visible');
  fireEvent.click(screen.getByText('Sortir'));
  await wait(50);
  cleanup();
  tokenStore.clear();
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("page d'accueil", () => {
  it('propose « Mon espace » et « Déconnexion » à un utilisateur connecté', async () => {
    showLanding();
    expect((await screen.findAllByRole('link', { name: 'Mon espace' }))[0]).toHaveAttribute('href', '/medecin');
    expect(screen.getByRole('button', { name: /Déconnexion/ })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Connexion|compte/ })).not.toBeInTheDocument();
  });

  it('propose « Connexion » à un visiteur', async () => {
    replies['POST /api/auth/refresh'] = { status: 401 };
    showLanding();
    expect(await screen.findByRole('link', { name: 'Connexion' })).toBeInTheDocument();
    expect(screen.queryByText('Mon espace')).not.toBeInTheDocument();
  });
});

describe('rafraîchissement automatique', () => {
  it.each([
    ['Mes rendez-vous', <MyAppointmentsPage key="p" />],
    ['Demandes de rendez-vous', <DoctorRequestsPage key="d" />],
    ['Mon agenda', <DoctorAgendaPage key="a" />],
  ])('%s : toutes les 15 secondes, seulement onglet visible', async (title, element) => {
    show(element);
    await screen.findByRole('heading', { name: title });
    expect(count(LIST)).toBe(1);
    await wait(15_500);
    expect(count(LIST)).toBe(2);
    setVisibility('hidden');
    await wait(45_000);
    expect(count(LIST)).toBe(2);
  });

  it('garde la demande affichée si un rafraîchissement échoue', async () => {
    show(<DoctorRequestsPage />);
    await screen.findByText('Accepter');
    replies[LIST] = { status: 400 };
    await wait(15_500);
    expect(await screen.findByText(/n'ont pas pu être chargées/)).toBeInTheDocument();
    expect(screen.getByText('Accepter')).toBeInTheDocument();
  });

  it("ouvre la salle seule, puis cesse d'interroger", async () => {
    show(<ConsultationRoomPage />);
    await screen.findByText(/pas encore ouverte/);
    replies['GET /api/appointments/a1'] = { status: 200, body: { ...APPOINTMENT, status: 'IN_PROGRESS' } };
    replies['GET /api/appointments/a1/consultation/join'] = { status: 200, body: { roomUrl: 'about:blank' } };
    await wait(15_500);
    expect(await screen.findByTitle('Salle de téléconsultation')).toBeInTheDocument();
    const before = calls.length;
    await wait(45_000);
    expect(calls).toHaveLength(before);
  });
});

describe('erreurs guidées', () => {
  it("propose la recherche par spécialité si l'assistant est indisponible", async () => {
    replies['POST /api/assistant/orientation'] = { status: 503, body: { code: 'ASSIST_UNAVAILABLE' } };
    show(<AssistantPage />);
    fireEvent.change(await screen.findByLabelText('Que ressentez vous ?'), { target: { value: 'Une question fictive' } });
    fireEvent.click(screen.getByText('Obtenir une orientation'));
    expect(await screen.findByRole('link', { name: /Chercher par spécialité/ })).toHaveAttribute('href', '/app/medecins');
  });

  it('recharge les créneaux quand le créneau choisi vient d\'être pris', async () => {
    replies['POST /api/appointments'] = { status: 409, body: { code: 'APPT_SLOT_TAKEN' } };
    show(<DoctorDetailPage />);
    fireEvent.click(await screen.findByText('10:30'));
    replies['GET /api/doctors/a1/booked-slots'] = { status: 200, body: { slots: [{ startAt: '2026-06-15T09:30:00Z' }] } };
    fireEvent.click(screen.getByText('Confirmer la demande'));
    expect(await screen.findAllByText(/vient d'être réservé/)).toHaveLength(2);
    await waitFor(() => expect(screen.queryByText('10:30')).not.toBeInTheDocument());
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });
});

describe('session expirée', () => {
  it('renvoie à la connexion avec un message', async () => {
    show(<MyAppointmentsPage />);
    await screen.findByText('Dr Exemple');
    replies[LIST] = { status: 401 };
    replies['POST /api/auth/refresh'] = { status: 401, body: { code: 'AUTH_REFRESH_INVALID' } };
    await wait(15_500);
    expect(await screen.findByText(/session a expiré/)).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Connexion' })).toBeInTheDocument();
  });

  it('ne déconnecte pas si le service de session est en panne', async () => {
    show(<MyAppointmentsPage />);
    await screen.findByText('Dr Exemple');
    replies[LIST] = { status: 401 };
    replies['POST /api/auth/refresh'] = { status: 503 };
    await wait(15_500);
    expect(screen.getByText('Dr Exemple')).toBeInTheDocument();
  });
});

describe('clavier', () => {
  it('place le focus dans la fenêtre, le garde, puis le rend avec Échap', async () => {
    show(<MyAppointmentsPage />);
    const opener = await screen.findByText('Annuler');
    opener.focus();
    fireEvent.click(opener);
    const dialog = screen.getByRole('dialog');
    expect(dialog).toHaveFocus();
    fireEvent.keyDown(dialog, { key: 'Tab', shiftKey: true });
    expect(screen.getByText("Confirmer l'annulation")).toHaveFocus();
    fireEvent.keyDown(screen.getByText("Confirmer l'annulation"), { key: 'Tab' });
    expect(screen.getByLabelText('Motif')).toHaveFocus();
    fireEvent.change(screen.getByLabelText('Motif'), { target: { value: 'Empêchement' } });
    expect(screen.getByLabelText('Motif')).toHaveFocus();
    fireEvent.keyDown(dialog, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(opener).toHaveFocus();
  });
});
