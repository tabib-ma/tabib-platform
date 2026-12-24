import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import { App } from './App';

describe('App', () => {
  it('affiche la page d\'accueil publique', async () => {
    render(<App />);
    expect(await screen.findByRole('heading', { name: /votre médecin, en ligne/i })).toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: /créer un compte/i }).length).toBeGreaterThan(0);
  });
});
