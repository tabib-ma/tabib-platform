/** Utilitaires sans dépendance à React : classes, dates, identifiants. */

export function cn(...parts: Array<string | false | null | undefined>): string {
  return parts.filter(Boolean).join(' ');
}

export function uuid(): string {
  return crypto.randomUUID();
}

export function fullName(firstName: string, lastName: string): string {
  return `${firstName} ${lastName}`.trim();
}

export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  const first = parts[0] ?? '';
  const last = parts[parts.length - 1] ?? '';
  if (!first) return '?';
  if (parts.length === 1) return first.slice(0, 2).toUpperCase();
  return ((first[0] ?? '') + (last[0] ?? '')).toUpperCase();
}

const DATE_FMT = new Intl.DateTimeFormat('fr-FR', {
  weekday: 'long',
  day: 'numeric',
  month: 'long',
});
const TIME_FMT = new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' });
const DAY_FMT = new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' });

export function formatDay(iso: string): string {
  const d = new Date(iso);
  const s = DATE_FMT.format(d);
  return s.charAt(0).toUpperCase() + s.slice(1);
}

export function formatTime(iso: string): string {
  return TIME_FMT.format(new Date(iso));
}

export function formatShortDate(iso: string): string {
  return DAY_FMT.format(new Date(iso));
}

export function formatDateTime(iso: string): string {
  return `${formatShortDate(iso)} à ${formatTime(iso)}`;
}

/** Regroupe des créneaux par jour (clé ISO du jour). */
export function groupByDay<T extends { startAt: string }>(items: T[]): Array<{ day: string; items: T[] }> {
  const map = new Map<string, T[]>();
  for (const item of items) {
    const key = item.startAt.slice(0, 10);
    const list = map.get(key) ?? [];
    list.push(item);
    map.set(key, list);
  }
  return [...map.entries()]
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([day, list]) => ({ day, items: list.sort((x, y) => x.startAt.localeCompare(y.startAt)) }));
}

/** Lien de salle Jitsi construit à partir de l'identifiant du rendez-vous. */
export function jitsiRoomUrl(appointmentId: string): string {
  return `https://meet.jit.si/tabib-${appointmentId}`;
}
