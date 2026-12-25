import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import * as icons from './icons';

describe('icônes de la maquette', () => {
  it.each(Object.entries(icons))('%s est décorative, à la taille et à la couleur demandées', (_name, Icon) => {
    const { container } = render(<Icon size={20} color="red" className="ic" />);
    const svg = container.querySelector('svg');
    // Masquée au lecteur d'écran : le nom d'un bouton ou d'un lien reste son seul texte.
    expect(svg).toHaveAttribute('aria-hidden', 'true');
    expect(svg).toHaveAttribute('width', '20');
    expect(svg).toHaveAttribute('fill', 'red');
    expect(svg).toHaveClass('ic');
    expect(svg?.querySelector('path')?.getAttribute('d')).toMatch(/^[Mm]/);
  });

  it('suit la couleur du texte par défaut', () => {
    const { container } = render(<icons.Search />);
    expect(container.querySelector('svg')).toHaveAttribute('fill', 'currentColor');
  });
});
