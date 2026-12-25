import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { AppProviders } from '../../app/providers';
import { ConsultationRoomPage } from './pages';

const ROOM = 'https://meet.jit.si/salle-fictive';
const APPOINTMENT = { id: 'a1', patientId: 'u1', doctorId: 'd1', doctorName: 'Dr Exemple', startAt: '2026-06-15T09:30:00Z', endAt: '2026-06-15T10:00:00Z', status: 'IN_PROGRESS' };
const USER = { id: 'u1', email: 'p@example.com', firstName: 'Test', lastName: 'Un', roles: ['PATIENT'], status: 'ACTIVE' };
const REPLIES: Record<string, unknown> = {
  '/api/auth/refresh': { accessToken: 'jeton' },
  '/api/auth/me': USER,
  '/api/appointments/a1': APPOINTMENT,
  '/api/appointments/a1/consultation/join': { roomUrl: ROOM },
};

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn(async (url: string) => new Response(JSON.stringify(REPLIES[url.split('?')[0] ?? ''] ?? {}), { status: 200 })));
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

it('propose la salle ouverte dans un nouvel onglet, en plus de la salle intégrée', async () => {
  render(
    <AppProviders>
      <MemoryRouter initialEntries={['/app/consultation/a1']}>
        <Routes>
          <Route path="/app/consultation/:id" element={<ConsultationRoomPage />} />
        </Routes>
      </MemoryRouter>
    </AppProviders>,
  );
  const link = await screen.findByRole('link', { name: /nouvel onglet/ });
  expect(link).toHaveAttribute('href', ROOM);
  expect(link).toHaveAttribute('target', '_blank');
  expect(link).toHaveAttribute('rel', 'noopener noreferrer');
  expect(screen.getByTitle('Salle de téléconsultation')).toBeInTheDocument();
});
