import { describe, expect, it, vi } from 'vitest';

// Navigateur réglé sur un autre fuseau, avant la création des formateurs.
vi.hoisted(() => vi.stubEnv('TZ', 'Asia/Tokyo'));

import { formatDateTime, formatDay, groupByDay, moroccoToIso } from './index';

describe("dates à l'heure du Maroc", () => {
  it("affiche l'heure du Maroc dans un navigateur réglé ailleurs", () => {
    expect(new Date('2026-06-15T09:30:00Z').getHours()).toBe(18);
    expect(formatDateTime('2026-06-15T09:30:00Z')).toBe('15/06/2026 à 10:30');
  });

  it('regroupe par jour marocain, pas par jour UTC', () => {
    const late = { startAt: '2026-06-15T23:30:00Z' };
    const groups = groupByDay([late, { startAt: '2026-06-15T10:00:00Z' }]);
    expect(groups.map((g) => g.day)).toEqual(['2026-06-15', '2026-06-16']);
    expect(formatDay(late.startAt)).toBe('Mardi 16 juin');
  });

  it("lit une saisie comme une heure du Maroc", () => {
    expect(moroccoToIso('2026-06-15T10:30')).toBe('2026-06-15T09:30:00.000Z');
  });
});
