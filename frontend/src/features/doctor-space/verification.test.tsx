import { afterEach, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ToastProvider } from '../../shared/ui';
import { DoctorProfilePage } from './pages';

const DOCTOR = { id: 'd1', displayName: 'Dr Exemple', specialties: [], consultationMode: 'VIDEO', slotDurationMinutes: 30, bio: null, licenseNumber: 'A-COMPLETER', timezone: 'Africa/Casablanca' };

function show(verificationStatus: string) {
  const profile = { ...DOCTOR, verificationStatus };
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    const path = url.split('?')[0] ?? '';
    if (path === '/api/doctors/me') return new Response(JSON.stringify(profile), { status: 200 });
    if (path === '/api/specialties') return new Response('[]', { status: 200 });
    return new Response(JSON.stringify({ code: 'COMMON_NOT_FOUND' }), { status: 404 });
  }));
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <ToastProvider><MemoryRouter><DoctorProfilePage /></MemoryRouter></ToastProvider>
    </QueryClientProvider>,
  );
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

it('explique au médecin en attente pourquoi les patients ne le voient pas', async () => {
  show('PENDING_REVIEW');
  expect(await screen.findByText('Les patients ne vous voient pas encore')).toBeInTheDocument();
  expect(screen.getByText(/Un administrateur doit valider votre fiche/)).toBeInTheDocument();
  expect(screen.queryByText(/d1/)).not.toBeInTheDocument();
});

it("n'affiche plus ce message une fois le médecin vérifié", async () => {
  show('VERIFIED');
  expect(await screen.findByText('Vérifié')).toBeInTheDocument();
  expect(screen.queryByText('Les patients ne vous voient pas encore')).not.toBeInTheDocument();
});
