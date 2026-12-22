/** Données en mémoire du backend de démonstration, aux formes des contrats de Touré. */
import type {
  Absence,
  AppointmentDetail,
  ConsultationMode,
  Role,
  Specialty,
  UserStatus,
  VerificationStatus,
  WeeklySlot,
} from '../types';

export interface MockAccount {
  id: string;
  email: string;
  pwd: string;
  firstName: string;
  lastName: string;
  roles: Role[];
  status: UserStatus;
  mfaEnabled: boolean;
  createdAt: string;
  doctorId?: string;
}

export interface MockDoctor {
  id: string;
  displayName: string;
  specialties: Specialty[];
  consultationMode: ConsultationMode;
  slotDurationMinutes: number;
  bio: string | null;
  licenseNumber: string;
  verificationStatus: VerificationStatus;
  version: number;
  timezone: string;
  weeklySlots: WeeklySlot[];
  absences: Absence[];
}

export const specialties: Specialty[] = [
  { code: 'GENERAL_MEDICINE', name: 'Médecine générale' },
  { code: 'CARDIOLOGY', name: 'Cardiologie' },
  { code: 'DERMATOLOGY', name: 'Dermatologie' },
  { code: 'PEDIATRICS', name: 'Pédiatrie' },
  { code: 'PSYCHIATRY', name: 'Psychiatrie' },
  { code: 'ENT', name: 'Oto-rhino-laryngologie' },
  { code: 'NUTRITION', name: 'Nutrition' },
];

function spec(code: string): Specialty {
  const found = specialties.find((s) => s.code === code);
  if (!found) throw new Error(`Spécialité inconnue : ${code}`);
  return found;
}

const WEEK: WeeklySlot[] = [
  { dayOfWeek: 'MONDAY', start: '09:00', end: '12:00' },
  { dayOfWeek: 'MONDAY', start: '14:00', end: '17:00' },
  { dayOfWeek: 'TUESDAY', start: '09:00', end: '12:00' },
  { dayOfWeek: 'WEDNESDAY', start: '09:00', end: '12:00' },
  { dayOfWeek: 'THURSDAY', start: '14:00', end: '17:00' },
  { dayOfWeek: 'FRIDAY', start: '09:00', end: '12:00' },
];

export const doctors: MockDoctor[] = [
  {
    id: 'doc-1',
    displayName: 'Dr Sofia El Amrani',
    specialties: [spec('GENERAL_MEDICINE')],
    consultationMode: 'VIDEO',
    slotDurationMinutes: 30,
    bio: "Médecin généraliste, dix ans d'expérience en suivi familial et prévention.",
    licenseNumber: 'MA-GEN-10294',
    verificationStatus: 'VERIFIED',
    version: 3,
    timezone: 'Africa/Casablanca',
    weeklySlots: WEEK,
    absences: [],
  },
  {
    id: 'doc-2',
    displayName: 'Dr Younes Berrada',
    specialties: [spec('CARDIOLOGY')],
    consultationMode: 'BOTH',
    slotDurationMinutes: 30,
    bio: 'Cardiologue, prise en charge de l\'hypertension et du suivi post-opératoire.',
    licenseNumber: 'MA-CAR-55210',
    verificationStatus: 'VERIFIED',
    version: 1,
    timezone: 'Africa/Casablanca',
    weeklySlots: WEEK,
    absences: [],
  },
  {
    id: 'doc-3',
    displayName: 'Dr Imane Tazi',
    specialties: [spec('DERMATOLOGY')],
    consultationMode: 'VIDEO',
    slotDurationMinutes: 20,
    bio: 'Dermatologue, acné, eczéma et dermatologie esthétique.',
    licenseNumber: 'MA-DER-33019',
    verificationStatus: 'VERIFIED',
    version: 1,
    timezone: 'Africa/Casablanca',
    weeklySlots: WEEK,
    absences: [],
  },
  {
    id: 'doc-4',
    displayName: 'Dr Khalid Mansouri',
    specialties: [spec('PEDIATRICS')],
    consultationMode: 'VIDEO',
    slotDurationMinutes: 30,
    bio: 'Pédiatre, suivi du nourrisson et de l\'enfant, vaccinations.',
    licenseNumber: 'MA-PED-77412',
    verificationStatus: 'VERIFIED',
    version: 1,
    timezone: 'Africa/Casablanca',
    weeklySlots: WEEK,
    absences: [],
  },
  {
    id: 'doc-5',
    displayName: 'Dr Nadia Fassi',
    specialties: [spec('PSYCHIATRY')],
    consultationMode: 'VIDEO',
    slotDurationMinutes: 45,
    bio: 'Psychiatre, anxiété, troubles du sommeil et accompagnement.',
    licenseNumber: 'MA-PSY-61238',
    verificationStatus: 'PENDING_REVIEW',
    version: 0,
    timezone: 'Africa/Casablanca',
    weeklySlots: WEEK,
    absences: [],
  },
];

const now = new Date();
const iso = (d: Date) => d.toISOString();

export const accounts: MockAccount[] = [
  {
    id: 'usr-patient',
    email: 'patient@tabib.ma',
    pwd: 'demo1234',
    firstName: 'Yasmine',
    lastName: 'Patient',
    roles: ['PATIENT'],
    status: 'ACTIVE',
    mfaEnabled: false,
    createdAt: iso(now),
  },
  {
    id: 'usr-doctor',
    email: 'medecin@tabib.ma',
    pwd: 'demo1234',
    firstName: 'Sofia',
    lastName: 'El Amrani',
    roles: ['DOCTOR'],
    status: 'ACTIVE',
    mfaEnabled: false,
    createdAt: iso(now),
    doctorId: 'doc-1',
  },
  {
    id: 'usr-admin',
    email: 'admin@tabib.ma',
    pwd: 'demo1234',
    firstName: 'Omar',
    lastName: 'Admin',
    roles: ['ADMIN'],
    status: 'ACTIVE',
    mfaEnabled: false,
    createdAt: iso(now),
  },
];

export const appointments: AppointmentDetail[] = [];

export const idempotency = new Map<string, AppointmentDetail>();

let seq = 100;
export function nextId(prefix: string): string {
  seq += 1;
  return `${prefix}-${seq}`;
}

export function accountById(id: string): MockAccount | undefined {
  return accounts.find((a) => a.id === id);
}

export function accountByEmail(email: string): MockAccount | undefined {
  return accounts.find((a) => a.email.toLowerCase() === email.toLowerCase());
}

export function doctorById(id: string): MockDoctor | undefined {
  return doctors.find((d) => d.id === id);
}

const DAY_INDEX: Record<string, number> = {
  SUNDAY: 0,
  MONDAY: 1,
  TUESDAY: 2,
  WEDNESDAY: 3,
  THURSDAY: 4,
  FRIDAY: 5,
  SATURDAY: 6,
};

/** Créneaux théoriques d'un médecin entre deux dates, selon son horaire hebdomadaire. */
export function theoreticalSlots(d: MockDoctor, from: Date, to: Date): Array<{ startAt: string; endAt: string }> {
  const out: Array<{ startAt: string; endAt: string }> = [];
  const step = d.slotDurationMinutes;
  const cursor = new Date(from);
  cursor.setHours(0, 0, 0, 0);
  for (let day = 0; day < 15 && cursor <= to; day += 1) {
    const dow = cursor.getDay();
    for (const block of d.weeklySlots) {
      if (DAY_INDEX[block.dayOfWeek] !== dow) continue;
      const [sh, sm] = block.start.split(':').map(Number);
      const [eh, em] = block.end.split(':').map(Number);
      const start = new Date(cursor);
      start.setHours(sh ?? 0, sm ?? 0, 0, 0);
      const end = new Date(cursor);
      end.setHours(eh ?? 0, em ?? 0, 0, 0);
      for (let t = new Date(start); t.getTime() + step * 60000 <= end.getTime(); t = new Date(t.getTime() + step * 60000)) {
        const s = new Date(t);
        const e = new Date(t.getTime() + step * 60000);
        if (s >= from && s <= to && s.getTime() > Date.now()) {
          out.push({ startAt: s.toISOString(), endAt: e.toISOString() });
        }
      }
    }
    cursor.setDate(cursor.getDate() + 1);
  }
  return out;
}
