import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor, within } from '@testing-library/react';
import { fireEvent } from '@testing-library/dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ToastProvider } from '../../shared/ui';
import { AdminVerificationPage } from './pages';

const LIST = 'GET /api/admin/doctors?status=PENDING_REVIEW&page=0&size=20';
const SECOND = 'GET /api/admin/doctors?status=PENDING_REVIEW&page=1&size=20';
const AMINA = {
  id: 'd1', displayName: 'Dr Amina Exemple', specialties: [{ code: 'CARDIOLOGY', name: 'Cardiologie' }],
  consultationMode: 'VIDEO', slotDurationMinutes: 30, bio: null, licenseNumber: 'LIC-1', verificationStatus: 'PENDING_REVIEW', version: 0,
};
const KARIM = { ...AMINA, id: 'd2', displayName: 'Dr Karim Exemple', licenseNumber: 'LIC-2' };
const pageOf = (content: unknown[], page = 0, totalElements = content.length) => ({ status: 200, body: { content, page, size: 20, totalElements } });

let replies: Record<string, { status: number; body: unknown }>;
let sent: Array<{ call: string; body: unknown }>;

beforeEach(() => {
  sent = [];
  replies = { [LIST]: pageOf([AMINA, KARIM]) };
  vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
    const call = `${init?.method ?? 'GET'} ${url}`;
    sent.push({ call, body: init?.body ? JSON.parse(String(init.body)) : undefined });
    const reply = replies[call] ?? { status: 503, body: { code: 'COMMON_SERVICE_UNAVAILABLE' } };
    return new Response(JSON.stringify(reply.body), { status: reply.status });
  }));
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

function show() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <ToastProvider><AdminVerificationPage /></ToastProvider>
    </QueryClientProvider>,
  );
}

async function rowOf(name: string) {
  const row = (await screen.findByText(name)).closest('tr');
  if (!row) throw new Error(`Ligne absente : ${name}`);
  return within(row);
}

/** Répond à la décision, puis rend la liste sans le médecin traité. */
function acceptDecision(id: string, rest: unknown[]) {
  replies[`PATCH /api/admin/doctors/${id}/verification`] = { status: 200, body: AMINA };
  replies[LIST] = pageOf(rest);
}

describe('médecins à vérifier', () => {
  it('affiche les médecins en attente', async () => {
    show();
    const row = await rowOf('Dr Amina Exemple');
    expect(row.getByText('LIC-1')).toBeInTheDocument();
    expect(row.getByText('Cardiologie')).toBeInTheDocument();
    expect(screen.getByText('Dr Karim Exemple')).toBeInTheDocument();
  });

  it('valide un médecin et met la liste à jour', async () => {
    show();
    const row = await rowOf('Dr Amina Exemple');
    acceptDecision('d1', [KARIM]);
    fireEvent.click(row.getByRole('button', { name: 'Valider' }));
    await waitFor(() => expect(screen.queryByText('Dr Amina Exemple')).not.toBeInTheDocument());
    expect(screen.getByText('Dr Karim Exemple')).toBeInTheDocument();
    expect(sent.find((s) => s.call.startsWith('PATCH'))?.body).toEqual({ status: 'VERIFIED' });
  });

  it('exige un commentaire pour refuser', async () => {
    show();
    const row = await rowOf('Dr Amina Exemple');
    acceptDecision('d1', [KARIM]);
    fireEvent.click(row.getByRole('button', { name: 'Refuser' }));
    const confirm = screen.getByRole('button', { name: 'Confirmer le refus' });
    expect(confirm).toBeDisabled();
    const comment = screen.getByRole('textbox', { name: 'Commentaire' });
    fireEvent.change(comment, { target: { value: '   ' } });
    expect(confirm).toBeDisabled();
    fireEvent.change(comment, { target: { value: ' Pièce manquante ' } });
    fireEvent.click(confirm);
    await waitFor(() => expect(screen.queryByText('Dr Amina Exemple')).not.toBeInTheDocument());
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(sent.find((s) => s.call.startsWith('PATCH'))?.body).toEqual({ status: 'REJECTED', comment: 'Pièce manquante' });
  });

  it("affiche l'échec d'une décision et garde le médecin dans la liste", async () => {
    show();
    const row = await rowOf('Dr Amina Exemple');
    replies['PATCH /api/admin/doctors/d1/verification'] = { status: 409, body: { code: 'DOC_VERSION_CONFLICT' } };
    fireEvent.click(row.getByRole('button', { name: 'Valider' }));
    expect(await screen.findByText(/Fiche modifiée entre temps/)).toBeInTheDocument();
    expect(screen.getByText('Dr Amina Exemple')).toBeInTheDocument();
  });
});

describe('états de la liste', () => {
  it("affiche une erreur, jamais une liste vide, si le chargement échoue", async () => {
    replies[LIST] = { status: 503, body: { code: 'COMMON_SERVICE_UNAVAILABLE' } };
    show();
    expect(await screen.findByText(/n'a pas pu être chargée/)).toBeInTheDocument();
    expect(screen.queryByText('Aucun médecin à vérifier')).not.toBeInTheDocument();
  });

  it("dit qu'il n'y a personne à vérifier", async () => {
    replies[LIST] = pageOf([]);
    show();
    expect(await screen.findByText('Aucun médecin à vérifier')).toBeInTheDocument();
  });

  it('revient à la page précédente quand la dernière se vide', async () => {
    replies[LIST] = pageOf([KARIM], 0, 21);
    replies[SECOND] = pageOf([AMINA], 1, 21);
    show();
    fireEvent.click(await screen.findByRole('button', { name: 'Suivant' }));
    const row = await rowOf('Dr Amina Exemple');
    acceptDecision('d1', [KARIM]);
    replies[SECOND] = pageOf([], 1, 20);
    fireEvent.click(row.getByRole('button', { name: 'Valider' }));
    expect(await screen.findByText('Dr Karim Exemple')).toBeInTheDocument();
  });
});
