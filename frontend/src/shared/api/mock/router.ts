/** Backend de démonstration : route (chemin + méthode) vers {status, body}, aux formes des contrats. */
import type {
  AppointmentDetail,
  AppointmentStatus,
  AppointmentView,
  DoctorCard,
  DoctorMe,
  DoctorProfile,
  OrientationResponse,
  Role,
  Specialty,
  UserProfile,
  UserStatus,
} from '../types';
import {
  accountByEmail,
  accountById,
  accounts,
  appointments,
  doctorById,
  doctors,
  idempotency,
  nextId,
  specialties,
  theoreticalSlots,
  type MockAccount,
  type MockDoctor,
} from './db';

export interface MockRequest {
  path: string;
  method: string;
  body?: unknown;
  token?: string | null;
  idempotencyKey?: string;
}

export interface MockResponse {
  status: number;
  body: unknown;
}

function ok(body: unknown, status = 200): MockResponse {
  return { status, body };
}

function fail(code: string, status: number): MockResponse {
  return { status, body: { code, status, title: code, timestamp: new Date().toISOString() } };
}

function userFrom(token?: string | null): MockAccount | undefined {
  if (!token || !token.startsWith('mock.')) return undefined;
  return accountById(token.slice(5));
}

function hasRole(a: MockAccount, role: Role): boolean {
  return a.roles.includes(role);
}

function profileOf(a: MockAccount): UserProfile {
  return {
    id: a.id,
    email: a.email,
    firstName: a.firstName,
    lastName: a.lastName,
    roles: a.roles,
    status: a.status,
    mfaEnabled: a.mfaEnabled,
    createdAt: a.createdAt,
  };
}

function cardOf(d: MockDoctor): DoctorCard {
  return {
    id: d.id,
    displayName: d.displayName,
    specialties: d.specialties,
    consultationMode: d.consultationMode,
    slotDurationMinutes: d.slotDurationMinutes,
  };
}

function profileDoctor(d: MockDoctor): DoctorProfile {
  return { ...cardOf(d), bio: d.bio };
}

function meOf(d: MockDoctor): DoctorMe {
  return {
    ...profileDoctor(d),
    licenseNumber: d.licenseNumber,
    verificationStatus: d.verificationStatus,
    version: d.version,
  };
}

function viewOf(a: AppointmentDetail): AppointmentView {
  return {
    id: a.id,
    patientId: a.patientId,
    doctorId: a.doctorId,
    doctorName: a.doctorName,
    startAt: a.startAt,
    endAt: a.endAt,
    status: a.status,
    createdAt: a.createdAt,
  };
}

function paginate<T>(items: T[], page: number, size: number) {
  const start = page * size;
  return { content: items.slice(start, start + size), page, size, totalElements: items.length };
}

function token(a: MockAccount): string {
  return `mock.${a.id}`;
}

const URGENCY_WORDS = ['douleur thoracique', 'poitrine', 'étouffe', 'etouffe', 'respirer', 'sang', 'évanoui', 'evanoui', 'avc', 'crise', 'urgence', 'suicide'];
const HINTS: Array<{ words: string[]; code: string }> = [
  { words: ['cœur', 'coeur', 'palpitation', 'tension', 'thorax'], code: 'CARDIOLOGY' },
  { words: ['peau', 'bouton', 'acné', 'acne', 'eczéma', 'eczema', 'cheveux'], code: 'DERMATOLOGY' },
  { words: ['enfant', 'bébé', 'bebe', 'nourrisson'], code: 'PEDIATRICS' },
  { words: ['anxiété', 'anxiete', 'stress', 'sommeil', 'déprime', 'deprime', 'moral'], code: 'PSYCHIATRY' },
  { words: ['gorge', 'oreille', 'nez', 'sinus'], code: 'ENT' },
  { words: ['poids', 'régime', 'regime', 'alimentation', 'nutrition'], code: 'NUTRITION' },
];

function orient(question: string): OrientationResponse {
  const t = question.toLowerCase();
  if (URGENCY_WORDS.some((w) => t.includes(w))) {
    return {
      emergency: true,
      message: "Vos symptômes peuvent relever d'une urgence. Appelez le 141 (SAMU) ou rendez vous aux urgences.",
      emergencyNumber: '141',
      disclaimer: "Cette orientation n'est pas un avis médical.",
    };
  }
  const hit = HINTS.find((h) => h.words.some((w) => t.includes(w)));
  const code = hit?.code ?? 'GENERAL_MEDICINE';
  const sp = specialties.find((s) => s.code === code) ?? { code, name: code };
  const list = doctors.filter((d) => d.verificationStatus === 'VERIFIED' && d.specialties.some((s) => s.code === code));
  const picked = list.length ? list : doctors.filter((d) => d.verificationStatus === 'VERIFIED');
  return {
    emergency: false,
    specialty: sp,
    confidence: hit ? 'MEDIUM' : 'LOW',
    explanation: `D'après votre description, une consultation en ${sp.name.toLowerCase()} semble adaptée.`,
    doctors: picked.slice(0, 5).map(cardOf),
    disclaimer: "Cette orientation n'est pas un avis médical.",
  };
}

function segments(path: string): string[] {
  const base = path.split('?')[0] ?? path;
  return base.split('/').filter(Boolean);
}

function queryOf(path: string): URLSearchParams {
  return new URLSearchParams(path.split('?')[1] ?? '');
}

function intParam(q: URLSearchParams, name: string, def: number): number {
  const raw = q.get(name);
  const n = raw === null ? NaN : Number(raw);
  return Number.isFinite(n) ? n : def;
}

export async function mockRouter(req: MockRequest): Promise<MockResponse> {
  await new Promise((r) => setTimeout(r, 160));
  const seg = segments(req.path);
  const q = queryOf(req.path);
  const method = req.method.toUpperCase();
  const body = (req.body ?? {}) as Record<string, unknown>;
  const me = userFrom(req.token);

  // ------- auth -------
  if (seg[0] === 'auth') {
    if (seg[1] === 'register' && method === 'POST') {
      const email = String(body.email ?? '').trim();
      const pwd = String(body.password ?? '');
      const firstName = String(body.firstName ?? '').trim();
      const lastName = String(body.lastName ?? '').trim();
      const role: Role = body.role === 'DOCTOR' ? 'DOCTOR' : 'PATIENT';
      if (!email || !firstName || !lastName) return fail('COMMON_VALIDATION_FAILED', 400);
      if (pwd.length < 12) return fail('AUTH_WEAK_PASSWORD', 422);
      if (accountByEmail(email)) return fail('AUTH_EMAIL_TAKEN', 409);
      const account: MockAccount = {
        id: nextId('usr'),
        email,
        pwd,
        firstName,
        lastName,
        roles: [role],
        status: 'ACTIVE',
        mfaEnabled: false,
        createdAt: new Date().toISOString(),
      };
      accounts.push(account);
      return ok(profileOf(account), 201);
    }
    if (seg[1] === 'login' && method === 'POST') {
      const account = accountByEmail(String(body.email ?? ''));
      if (!account || account.pwd !== String(body.password ?? '') || account.status === 'DISABLED') {
        return fail('AUTH_INVALID_CREDENTIALS', 401);
      }
      if (account.mfaEnabled) return ok({ mfaRequired: true, mfaToken: `mfa.${account.id}` });
      return ok({ accessToken: token(account), tokenType: 'Bearer', expiresIn: 900 });
    }
    if (seg[1] === 'mfa' && seg[2] === 'verify' && method === 'POST') {
      const mfaToken = String(body.mfaToken ?? '');
      const account = mfaToken.startsWith('mfa.') ? accountById(mfaToken.slice(4)) : undefined;
      if (!account) return fail('AUTH_MFA_TOKEN_EXPIRED', 401);
      return ok({ accessToken: token(account), tokenType: 'Bearer', expiresIn: 900 });
    }
    if (seg[1] === 'refresh' && method === 'POST') return fail('AUTH_REFRESH_INVALID', 401);
    if (seg[1] === 'logout' && method === 'POST') return ok(null, 204);
    if (seg[1] === 'me' && method === 'GET') {
      if (!me) return fail('COMMON_UNAUTHORIZED', 401);
      return ok(profileOf(me));
    }
    if (seg[1] === 'mfa' && seg[2] === 'setup' && method === 'POST') {
      if (!me) return fail('COMMON_UNAUTHORIZED', 401);
      return ok({ qrCodePngBase64: 'iVBORw0KGgo='.repeat(12), manualEntryKey: 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567' }); // gitleaks:allow (valeur factice de démonstration)
    }
    if (seg[1] === 'mfa' && seg[2] === 'confirm' && method === 'POST') {
      if (!me) return fail('COMMON_UNAUTHORIZED', 401);
      me.mfaEnabled = true;
      return ok({ recoveryCodes: ['a1b2-c3d4', 'e5f6-g7h8', 'i9j0-k1l2', 'm3n4-o5p6', 'q7r8-s9t0', 'u1v2-w3x4', 'y5z6-a7b8', 'c9d0-e1f2', 'g3h4-i5j6', 'k7l8-m9n0'] });
    }
  }

  // ------- admin users (auth-service) -------
  if (seg[0] === 'admin' && seg[1] === 'users') {
    if (!me || !hasRole(me, 'ADMIN')) return fail('COMMON_FORBIDDEN', 403);
    if (seg.length === 2 && method === 'GET') {
      const role = q.get('role');
      const status = q.get('status');
      const list = accounts
        .filter((a) => (role ? a.roles.includes(role as Role) : true))
        .filter((a) => (status ? a.status === (status as UserStatus) : true))
        .map(profileOf);
      return ok(paginate(list, intParam(q, 'page', 0), intParam(q, 'size', 20)));
    }
    if (seg[3] === 'status' && method === 'PATCH') {
      const target = accountById(seg[2] ?? '');
      if (!target) return fail('AUTH_USER_NOT_FOUND', 404);
      const next = body.status === 'DISABLED' ? 'DISABLED' : 'ACTIVE';
      if (target.id === me.id && next === 'DISABLED') return fail('AUTH_CANNOT_DISABLE_SELF', 409);
      target.status = next;
      return ok(profileOf(target));
    }
  }

  // ------- specialties -------
  if (seg[0] === 'specialties' && method === 'GET') return ok(specialties);
  if (seg[0] === 'admin' && seg[1] === 'specialties') {
    if (!me || !hasRole(me, 'ADMIN')) return fail('COMMON_FORBIDDEN', 403);
    if (seg.length === 2 && method === 'POST') {
      const code = String(body.code ?? '').toUpperCase().trim();
      const name = String(body.name ?? '').trim();
      if (!/^[A-Z]+(_[A-Z]+)*$/.test(code) || name.length < 2) return fail('COMMON_VALIDATION_FAILED', 400);
      if (specialties.some((s) => s.code === code || s.name.toLowerCase() === name.toLowerCase())) return fail('DOC_SPECIALTY_TAKEN', 409);
      const created: Specialty = { code, name };
      specialties.push(created);
      return ok(created, 201);
    }
    if (seg.length === 3 && method === 'PUT') {
      const target = specialties.find((s) => s.code === seg[2]);
      if (!target) return fail('DOC_SPECIALTY_UNKNOWN', 404);
      target.name = String(body.name ?? target.name).trim();
      return ok(target);
    }
    if (seg.length === 3 && method === 'DELETE') {
      const idx = specialties.findIndex((s) => s.code === seg[2]);
      if (idx < 0) return fail('DOC_SPECIALTY_UNKNOWN', 404);
      if (doctors.some((d) => d.specialties.some((s) => s.code === seg[2]))) return fail('DOC_SPECIALTY_IN_USE', 409);
      specialties.splice(idx, 1);
      return ok(null, 204);
    }
  }

  // ------- admin doctor verification (doctor-service) -------
  if (seg[0] === 'admin' && seg[1] === 'doctors' && seg[3] === 'verification' && method === 'PATCH') {
    if (!me || !hasRole(me, 'ADMIN')) return fail('COMMON_FORBIDDEN', 403);
    const d = doctorById(seg[2] ?? '');
    if (!d) return fail('DOC_NOT_FOUND', 404);
    const status = body.status === 'REJECTED' ? 'REJECTED' : 'VERIFIED';
    if (status === 'REJECTED' && !body.comment) return fail('COMMON_VALIDATION_FAILED', 400);
    d.verificationStatus = status;
    d.version += 1;
    return ok(meOf(d));
  }

  // ------- admin appointment stats (appointment-service) -------
  if (seg[0] === 'admin' && seg[1] === 'appointments' && seg[2] === 'stats' && method === 'GET') {
    if (!me || !hasRole(me, 'ADMIN')) return fail('COMMON_FORBIDDEN', 403);
    const from = q.get('from') ?? new Date().toISOString().slice(0, 10);
    const to = q.get('to') ?? from;
    const days: Array<{ day: string; counts: Partial<Record<AppointmentStatus, number>> }> = [];
    const cur = new Date(from + 'T00:00:00Z');
    const end = new Date(to + 'T00:00:00Z');
    for (let i = 0; i < 60 && cur <= end; i += 1) {
      const day = cur.toISOString().slice(0, 10);
      const counts: Partial<Record<AppointmentStatus, number>> = {};
      for (const a of appointments.filter((x) => x.startAt.slice(0, 10) === day)) {
        counts[a.status] = (counts[a.status] ?? 0) + 1;
      }
      days.push({ day, counts });
      cur.setUTCDate(cur.getUTCDate() + 1);
    }
    return ok({ from, to, days });
  }

  // ------- doctors (catalogue) -------
  if (seg[0] === 'doctors') {
    // booked-slots est servi par appointment-service mais via /api/doctors/{id}/booked-slots
    if (seg.length === 3 && seg[2] === 'booked-slots' && method === 'GET') {
      const d = doctorById(seg[1] ?? '');
      if (!d) return ok({ doctorId: seg[1] ?? '', slots: [] });
      const taken = appointments
        .filter((a) => a.doctorId === d.id && ['PENDING', 'CONFIRMED', 'IN_PROGRESS'].includes(a.status))
        .map((a) => ({ startAt: a.startAt, endAt: a.endAt }));
      return ok({ doctorId: d.id, slots: taken });
    }
    if (seg.length === 1 && method === 'GET') {
      const code = q.get('specialty');
      const list = doctors
        .filter((d) => d.verificationStatus === 'VERIFIED')
        .filter((d) => (code ? d.specialties.some((s) => s.code === code) : true))
        .map(cardOf);
      return ok(paginate(list, intParam(q, 'page', 0), intParam(q, 'size', 20)));
    }
    if (seg[1] === 'me') {
      if (!me || !hasRole(me, 'DOCTOR')) return fail('COMMON_FORBIDDEN', 403);
      const d = me.doctorId ? doctorById(me.doctorId) : undefined;
      if (!d) return fail('DOC_PROFILE_NOT_FOUND', 404);
      if (seg.length === 2 && method === 'GET') return ok(meOf(d));
      if (seg[2] === 'schedule' && method === 'GET') {
        return ok({ doctorId: d.id, version: Math.max(d.version, 1), timezone: d.timezone, slotDurationMinutes: d.slotDurationMinutes, weeklySlots: d.weeklySlots, absences: d.absences });
      }
      if (seg.length === 2 && method === 'PUT') {
        d.displayName = String(body.displayName ?? d.displayName);
        d.bio = body.bio !== undefined ? String(body.bio) : d.bio;
        d.licenseNumber = String(body.licenseNumber ?? d.licenseNumber);
        d.consultationMode = (body.consultationMode as MockDoctor['consultationMode']) ?? d.consultationMode;
        if (Array.isArray(body.specialtyCodes)) {
          d.specialties = (body.specialtyCodes as string[])
            .map((c) => specialties.find((s) => s.code === c))
            .filter((s): s is Specialty => Boolean(s));
        }
        d.version += 1;
        return ok(meOf(d));
      }
      if (seg[2] === 'schedule' && method === 'PUT') {
        d.timezone = String(body.timezone ?? d.timezone);
        d.slotDurationMinutes = Number(body.slotDurationMinutes ?? d.slotDurationMinutes);
        if (Array.isArray(body.weeklySlots)) d.weeklySlots = body.weeklySlots as MockDoctor['weeklySlots'];
        d.version += 1;
        return ok({ doctorId: d.id, version: d.version, timezone: d.timezone, slotDurationMinutes: d.slotDurationMinutes, weeklySlots: d.weeklySlots, absences: d.absences });
      }
      if (seg[2] === 'absences' && seg.length === 3 && method === 'POST') {
        const absence = { id: nextId('abs'), from: String(body.from ?? ''), to: String(body.to ?? ''), reason: body.reason ? String(body.reason) : null };
        d.absences.push(absence);
        return ok(absence, 201);
      }
      if (seg[2] === 'absences' && seg.length === 4 && method === 'DELETE') {
        d.absences = d.absences.filter((x) => x.id !== seg[3]);
        return ok(null, 204);
      }
    }
    if (seg.length === 2 && method === 'GET') {
      const d = doctorById(seg[1] ?? '');
      if (!d || d.verificationStatus !== 'VERIFIED') return fail('DOC_NOT_FOUND', 404);
      return ok(profileDoctor(d));
    }
    if (seg.length === 3 && seg[2] === 'slots' && method === 'GET') {
      const d = doctorById(seg[1] ?? '');
      if (!d) return fail('DOC_NOT_FOUND', 404);
      const from = new Date(q.get('from') ?? new Date().toISOString());
      const to = new Date(q.get('to') ?? new Date(Date.now() + 14 * 86400000).toISOString());
      return ok({ doctorId: d.id, slotDurationMinutes: d.slotDurationMinutes, slots: theoreticalSlots(d, from, to) });
    }
    if (seg.length === 3 && seg[2] === 'schedule' && method === 'GET') {
      const d = doctorById(seg[1] ?? '');
      if (!d) return fail('DOC_NOT_FOUND', 404);
      return ok({ doctorId: d.id, version: Math.max(d.version, 1), timezone: d.timezone, slotDurationMinutes: d.slotDurationMinutes, weeklySlots: d.weeklySlots, absences: d.absences });
    }
  }

  // ------- appointments -------
  if (seg[0] === 'appointments') {
    if (!me) return fail('COMMON_UNAUTHORIZED', 401);

    if (seg.length === 1 && method === 'POST') {
      if (req.idempotencyKey && idempotency.has(req.idempotencyKey)) {
        const prev = idempotency.get(req.idempotencyKey);
        if (prev) return ok(prev, 201);
      }
      const d = doctorById(String(body.doctorId ?? ''));
      if (!d) return fail('DOC_NOT_FOUND', 404);
      const startAt = String(body.startAt ?? '');
      if (!startAt || new Date(startAt).getTime() < Date.now()) return fail('APPT_SLOT_IN_PAST', 422);
      if (appointments.some((a) => a.doctorId === d.id && a.startAt === startAt && ['PENDING', 'CONFIRMED', 'IN_PROGRESS'].includes(a.status))) {
        return fail('APPT_SLOT_TAKEN', 409);
      }
      const endAt = new Date(new Date(startAt).getTime() + d.slotDurationMinutes * 60000).toISOString();
      const created: AppointmentDetail = {
        id: nextId('apt'),
        patientId: me.id,
        doctorId: d.id,
        doctorName: d.displayName,
        startAt,
        endAt,
        status: 'PENDING',
        createdAt: new Date().toISOString(),
        reason: body.reason ? String(body.reason) : null,
        cancelReason: null,
      };
      appointments.unshift(created);
      if (req.idempotencyKey) idempotency.set(req.idempotencyKey, created);
      return ok(created, 201);
    }

    if (seg[1] === 'me' && method === 'GET') {
      const mine = appointments.filter((a) => (hasRole(me, 'DOCTOR') && me.doctorId ? a.doctorId === me.doctorId : a.patientId === me.id));
      const status = q.get('status');
      const filtered = status ? mine.filter((a) => a.status === status) : mine;
      return ok(paginate(filtered.map(viewOf), intParam(q, 'page', 0), intParam(q, 'size', 20)));
    }

    const apt = appointments.find((a) => a.id === seg[1]);
    if (!apt) return fail('APPT_NOT_FOUND', 404);
    const isDoctor = hasRole(me, 'DOCTOR') && apt.doctorId === me.doctorId;
    const isPatient = apt.patientId === me.id;
    if (!isDoctor && !isPatient && !hasRole(me, 'ADMIN')) return fail('APPT_FORBIDDEN', 403);

    if (seg.length === 2 && method === 'GET') return ok(apt);

    if (seg[2] === 'confirm' && method === 'PATCH') {
      if (!isDoctor) return fail('APPT_FORBIDDEN', 403);
      if (apt.status !== 'PENDING') return fail('APPT_ILLEGAL_TRANSITION', 409);
      apt.status = 'CONFIRMED';
      return ok(apt);
    }
    if (seg[2] === 'reject' && method === 'PATCH') {
      if (!isDoctor) return fail('APPT_FORBIDDEN', 403);
      if (apt.status !== 'PENDING') return fail('APPT_ILLEGAL_TRANSITION', 409);
      const reason = String(body.reason ?? '');
      if (reason.trim().length < 3) return fail('APPT_REJECTION_REASON_REQUIRED', 422);
      apt.status = 'REJECTED';
      apt.cancelReason = reason;
      return ok(apt);
    }
    if (seg[2] === 'cancel' && method === 'PATCH') {
      if (apt.status !== 'PENDING' && apt.status !== 'CONFIRMED') return fail('APPT_ILLEGAL_TRANSITION', 409);
      apt.status = 'CANCELLED';
      apt.cancelReason = body.reason ? String(body.reason) : null;
      return ok(apt);
    }
    if (seg[2] === 'consultation' && seg[3] === 'start' && method === 'POST') {
      if (!isDoctor) return fail('APPT_FORBIDDEN', 403);
      if (apt.status !== 'CONFIRMED') return fail('APPT_ILLEGAL_TRANSITION', 409);
      apt.status = 'IN_PROGRESS';
      const until = new Date(new Date(apt.endAt).getTime() + 30 * 60000).toISOString();
      return ok({ roomUrl: `https://meet.jit.si/${crypto.randomUUID()}`, availableUntil: until });
    }
    if (seg[2] === 'consultation' && seg[3] === 'join' && method === 'GET') {
      if (apt.status !== 'IN_PROGRESS') return fail('APPT_OUTSIDE_CONSULTATION_WINDOW', 409);
      const until = new Date(new Date(apt.endAt).getTime() + 30 * 60000).toISOString();
      return ok({ roomUrl: `https://meet.jit.si/${crypto.randomUUID()}`, availableUntil: until });
    }
    if (seg[2] === 'consultation' && seg[3] === 'end' && method === 'POST') {
      if (!isDoctor) return fail('APPT_FORBIDDEN', 403);
      if (apt.status !== 'IN_PROGRESS') return fail('APPT_ILLEGAL_TRANSITION', 409);
      apt.status = 'COMPLETED';
      return ok(apt);
    }
  }

  // ------- assistant -------
  if (seg[0] === 'assistant' && seg[1] === 'orientation' && method === 'POST') {
    const question = String(body.question ?? '').trim();
    if (question.length < 10) return fail('ASSIST_QUESTION_INVALID', 422);
    return ok(orient(question));
  }

  return fail('COMMON_ROUTE_NOT_FOUND', 404);
}
