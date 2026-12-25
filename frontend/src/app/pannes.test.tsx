/** Une panne doit se dire : jamais « aucun résultat » ni « introuvable » quand rien n'a pu être chargé. */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { onlineManager } from '@tanstack/react-query';
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { tokenStore } from '../shared/api';
import { AppProviders } from './providers';
import { ProtectedRoute } from './ProtectedRoute';
import { useAuth } from '../features/auth';
import { ConsultationRoomPage, MyAppointmentsPage, PatientHome } from '../features/appointments/pages';
import { DoctorDetailPage, DoctorsPage } from '../features/doctors/pages';
import { DoctorProfilePage } from '../features/doctor-space/pages';

type Reply = { status: number; body?: unknown } | 'coupure';
const USER = { id: 'u1', email: 'p@example.com', firstName: 'Test', lastName: 'Un', roles: ['PATIENT'], status: 'ACTIVE' };
const APPOINTMENT = { id: 'a1', patientId: 'u1', doctorId: 'd1', doctorName: 'Dr Exemple', startAt: '2026-06-15T09:30:00Z', endAt: '2026-06-15T10:00:00Z', status: 'PENDING' };
const DOCTOR = { id: 'd1', displayName: 'Dr Exemple', specialties: [], consultationMode: 'VIDEO', slotDurationMinutes: 30, bio: null };
const [MINE, ONE, JOIN] = ['GET /api/appointments/me', 'GET /api/appointments/a1', 'GET /api/appointments/a1/consultation/join'];
const [DOCTORS, SPECIALTIES] = ['GET /api/doctors', 'GET /api/specialties'];
const [SHEET, SLOTS, BOOKED] = ['GET /api/doctors/a1', 'GET /api/doctors/a1/slots', 'GET /api/doctors/a1/booked-slots'];
const ok = (body: unknown): Reply => ({ status: 200, body });
const page = (...content: unknown[]) => ({ content, page: 0, size: 20, totalElements: content.length });
const DOWN: Reply = { status: 503, body: { code: 'COMMON_SERVICE_UNAVAILABLE' } };
const STARTED = ok({ ...APPOINTMENT, status: 'IN_PROGRESS' });
const NOT_LOADED = /Vos rendez-vous n'ont pas pu être chargés/;
let replies: Record<string, Reply>;

function SignOut() {
  const { logout } = useAuth();
  return <button onClick={() => void logout()}>Sortir</button>;
}

const wait = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

/** Trois temps : la session, les requêtes de l'écran avec leurs nouvelles tentatives (trois secondes), celles qui en dépendent. */
async function show(element: React.ReactNode) {
  render(
    <AppProviders>
      <MemoryRouter initialEntries={['/espace/a1']}>
        <SignOut />
        <Routes>
          <Route element={<ProtectedRoute roles={['PATIENT']} />}>
            <Route path="/espace/:id" element={element} />
          </Route>
          <Route path="*" element={<p>Ailleurs</p>} />
        </Routes>
      </MemoryRouter>
    </AppProviders>,
  );
  for (let i = 0; i < 3; i += 1) await wait(4_000);
}

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true });
  replies = {
    'POST /api/auth/refresh': ok({ accessToken: 'jeton' }),
    'GET /api/auth/me': ok(USER),
    'POST /api/auth/logout': { status: 204 },
    [SPECIALTIES]: ok([{ code: 'CARDIO', name: 'Cardiologie' }]),
    [MINE]: ok(page(APPOINTMENT)),
    [ONE]: ok(APPOINTMENT),
    [JOIN]: ok({ roomUrl: 'about:blank' }),
    [DOCTORS]: ok(page(DOCTOR)),
    [SHEET]: ok(DOCTOR),
    [SLOTS]: ok({ slots: [{ startAt: '2026-06-15T09:30:00Z', endAt: '2026-06-15T10:00:00Z' }] }),
    [BOOKED]: ok({ slots: [] }),
  };
  vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
    const reply = replies[`${init?.method ?? 'GET'} ${url.split('?')[0]}`] ?? DOWN;
    if (reply === 'coupure') throw new TypeError('Failed to fetch');
    return new Response(reply.body === undefined ? null : JSON.stringify(reply.body), { status: reply.status });
  }));
});

afterEach(async () => {
  onlineManager.setOnline(true);
  fireEvent.click(screen.getByText('Sortir'));
  await wait(50);
  cleanup();
  tokenStore.clear();
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('service en panne', () => {
  it.each([
    ['la recherche', <DoctorsPage key="e" />, [DOCTORS, SPECIALTIES], "Les médecins n'ont pas pu être chargés.", 'Aucun médecin trouvé', ['Dr Exemple', 'Cardiologie']],
    ['la fiche médecin', <DoctorDetailPage key="e" />, [SHEET, SLOTS, BOOKED], "La fiche du médecin n'a pas pu être chargée.", 'Médecin introuvable', ['Dr Exemple', '10:30']],
    ['les créneaux', <DoctorDetailPage key="e" />, [BOOKED], "Les créneaux n'ont pas pu être chargés.", 'Aucun créneau disponible', ['10:30']],
    ['la consultation', <ConsultationRoomPage key="e" />, [ONE], "La consultation n'a pas pu être chargée.", 'Consultation introuvable', ["La salle n'est pas encore ouverte"]],
  ])('%s : la panne est dite, un clic sur « Réessayer » recharge tout', async (_name, element, calls, message, misleading, contents) => {
    const healthy = { ...replies };
    for (const call of calls) replies[call] = DOWN;
    await show(element);
    expect(screen.getByText(message)).toBeInTheDocument();
    expect(screen.getByText(/Service momentanément indisponible/)).toBeInTheDocument();
    expect(screen.queryByText(misleading)).not.toBeInTheDocument();
    replies = healthy;
    fireEvent.click(screen.getByRole('button', { name: 'Réessayer' }));
    for (const content of contents) expect(await screen.findByText(content)).toBeInTheDocument();
    expect(screen.queryByText(/pas pu être/)).not.toBeInTheDocument();
  });

  it("l'accueil patient le dit, se rétablit seul, puis garde le rendez-vous affiché", async () => {
    replies[MINE] = DOWN;
    await show(<PatientHome />);
    expect(screen.getByText(NOT_LOADED)).toBeInTheDocument();
    expect(screen.queryByText('Aucun rendez-vous à venir')).not.toBeInTheDocument();
    replies[MINE] = ok(page(APPOINTMENT));
    await wait(20_000);
    expect(screen.getByText('Dr Exemple')).toBeInTheDocument();
    expect(screen.queryByText(NOT_LOADED)).not.toBeInTheDocument();
    replies[MINE] = DOWN;
    await wait(20_000);
    expect(screen.getByText(NOT_LOADED)).toBeInTheDocument();
    expect(screen.getByText('Dr Exemple')).toBeInTheDocument();
  });

  it('la salle ne dit pas « pas encore ouverte » si le médecin a déjà démarré', async () => {
    replies[ONE] = STARTED;
    replies[JOIN] = DOWN;
    await show(<ConsultationRoomPage />);
    expect(screen.getByText("La salle n'a pas pu être ouverte.")).toBeInTheDocument();
    expect(screen.queryByText("La salle n'est pas encore ouverte")).not.toBeInTheDocument();
    replies[JOIN] = ok({ roomUrl: 'about:blank' });
    fireEvent.click(screen.getByRole('button', { name: 'Réessayer' }));
    expect(await screen.findByTitle('Salle de téléconsultation')).toBeInTheDocument();
  });

  it('garde la fiche déjà chargée, sauf si le médecin a été retiré', async () => {
    const reload = async (reply: Reply) => {
      replies[SHEET] = reply;
      await wait(31_000);
      act(() => { onlineManager.setOnline(false); onlineManager.setOnline(true); });
      await wait(5_000);
    };
    await show(<DoctorDetailPage />);
    await reload(DOWN);
    expect(screen.getByText('Dr Exemple')).toBeInTheDocument();
    await reload({ status: 404, body: { code: 'DOC_NOT_FOUND' } });
    expect(screen.getByText('Médecin introuvable')).toBeInTheDocument();
  });

  it.each([
    ['button', 'Mes rendez-vous', <ConsultationRoomPage key="e" />, ONE],
    ['link', 'Retour à la recherche', <DoctorDetailPage key="e" />, SHEET],
  ])('garde une sortie (%s « %s »)', async (role, name, element, call) => {
    replies[call] = DOWN;
    await show(element);
    expect(screen.getByRole('button', { name: 'Réessayer' })).toBeInTheDocument();
    expect(screen.getByRole(role, { name })).toBeInTheDocument();
  });
});

describe('réseau coupé ou saturé', () => {
  it.each([
    ['la recherche', <DoctorsPage key="e" />, "Les médecins n'ont pas pu être chargés.", 'Aucun médecin trouvé'],
    ["l'accueil patient", <PatientHome key="e" />, NOT_LOADED, 'Aucun rendez-vous à venir'],
    ['mes rendez-vous', <MyAppointmentsPage key="e" />, NOT_LOADED, "Vous n'avez pas encore de rendez-vous"],
  ])('%s ne prétend pas que la liste est vide', async (_name, element, message, misleading) => {
    onlineManager.setOnline(false);
    await show(element);
    expect(screen.getByText(message)).toBeInTheDocument();
    expect(screen.queryByText(misleading)).not.toBeInTheDocument();
  });

  it.each<[string, Reply]>([
    ["une requête qui n'aboutit pas", 'coupure'],
    ['un trop grand nombre de requêtes', { status: 429, body: { code: 'COMMON_RATE_LIMITED' } }],
  ])('%s ne veut pas dire « introuvable »', async (_name, reply) => {
    replies[SHEET] = reply;
    await show(<DoctorDetailPage />);
    expect(screen.getByText("La fiche du médecin n'a pas pu être chargée.")).toBeInTheDocument();
    expect(screen.queryByText('Médecin introuvable')).not.toBeInTheDocument();
  });
});

describe('vraies réponses du serveur', () => {
  it.each([
    [200, 'Aucun médecin trouvé', <DoctorsPage key="e" />, DOCTORS, page()],
    [200, 'Aucun rendez-vous à venir', <PatientHome key="e" />, MINE, page()],
    [200, "Vous n'avez pas encore de rendez-vous", <MyAppointmentsPage key="e" />, MINE, page()],
    [200, 'Aucun créneau disponible', <DoctorDetailPage key="e" />, SLOTS, { slots: [] }],
    [400, 'Médecin introuvable', <DoctorDetailPage key="e" />, SHEET, { code: 'COMMON_VALIDATION_FAILED' }],
    [403, 'Consultation introuvable', <ConsultationRoomPage key="e" />, ONE, { code: 'APPT_FORBIDDEN' }],
    [404, 'Médecin introuvable', <DoctorDetailPage key="e" />, SHEET, { code: 'DOC_NOT_FOUND' }],
  ])('%i garde « %s »', async (status, text, element, call, body) => {
    replies[call] = { status, body };
    await show(element);
    expect(screen.getByText(text)).toBeInTheDocument();
    expect(screen.queryByText(/pas pu être/)).not.toBeInTheDocument();
  });

  it('409 garde « pas encore ouverte » tant que la salle est fermée', async () => {
    replies[ONE] = STARTED;
    replies[JOIN] = { status: 409, body: { code: 'APPT_OUTSIDE_CONSULTATION_WINDOW' } };
    await show(<ConsultationRoomPage />);
    expect(screen.getByText("La salle n'est pas encore ouverte")).toBeInTheDocument();
  });
});

describe('espace du médecin', () => {
  const [PROFILE, SCHEDULE] = ['GET /api/doctors/me', 'GET /api/doctors/me/schedule'];

  beforeEach(() => {
    replies[PROFILE] = ok({ ...DOCTOR, displayName: 'Dr Enregistré', licenseNumber: 'MA-GEN-00000', verificationStatus: 'VERIFIED' });
    replies[SCHEDULE] = ok({ version: 1, timezone: 'Africa/Casablanca', slotDurationMinutes: 30, weeklySlots: [], absences: [] });
  });

  it("ne fait pas remplir une fiche qui n'a pas été chargée : l'enregistrer remplacerait la vraie", async () => {
    const healthy = { ...replies };
    for (const call of [PROFILE, SPECIALTIES]) replies[call] = DOWN;
    await show(<DoctorProfilePage />);
    expect(screen.getByText("Votre fiche n'a pas pu être chargée.")).toBeInTheDocument();
    expect(screen.queryByText('Enregistrer la fiche')).not.toBeInTheDocument();
    replies = healthy;
    fireEvent.click(screen.getByRole('button', { name: 'Réessayer' }));
    expect(await screen.findByDisplayValue('Dr Enregistré')).toBeInTheDocument();
    expect(await screen.findByText('Cardiologie')).toBeInTheDocument();
  });

  it("garde la saisie si un rechargement échoue, sans inviter à tout remplir", async () => {
    await show(<DoctorProfilePage />);
    fireEvent.change(screen.getByLabelText('Nom affiché'), { target: { value: 'Dr Modifié' } });
    replies[PROFILE] = DOWN;
    await wait(31_000);
    act(() => { onlineManager.setOnline(false); onlineManager.setOnline(true); });
    await wait(5_000);
    expect(screen.getByDisplayValue('Dr Modifié')).toBeInTheDocument();
    expect(screen.queryByText(/Renseignez votre fiche/)).not.toBeInTheDocument();
  });

  it("404 garde le formulaire vide quand la fiche n'existe pas encore", async () => {
    replies[PROFILE] = { status: 404, body: { code: 'DOC_PROFILE_NOT_FOUND' } };
    await show(<DoctorProfilePage />);
    expect(screen.getByText(/Renseignez votre fiche/)).toBeInTheDocument();
    expect(screen.getByText('Enregistrer la fiche')).toBeInTheDocument();
  });

  it("ne dit pas « aucune absence » quand elles n'ont pas été chargées", async () => {
    const healthy = { ...replies };
    replies[SCHEDULE] = DOWN;
    await show(<DoctorProfilePage />);
    expect(screen.getByText("Vos absences n'ont pas pu être chargées.")).toBeInTheDocument();
    expect(screen.queryByText('Aucune absence déclarée.')).not.toBeInTheDocument();
    replies = healthy;
    fireEvent.click(screen.getAllByRole('button', { name: 'Réessayer' })[0] as HTMLElement);
    expect(await screen.findByText('Aucune absence déclarée.')).toBeInTheDocument();
    expect(screen.getByText("Enregistrer l'horaire")).toBeInTheDocument();
  });
});
