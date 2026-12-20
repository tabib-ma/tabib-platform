import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import { App } from './App';

describe('App', () => {
  it('affiche le nom de la plateforme', () => {
    render(<App />);
    expect(screen.getByRole('heading', { name: 'Tabib' })).toBeInTheDocument();
  });
});
