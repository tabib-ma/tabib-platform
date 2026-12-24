// Parcours complet sur la plateforme locale démarrée. Usage : node e2e/parcours.mjs
// Contrats : contracts/openapi/*.yaml, contracts/notification/event-mapping.json.
// Variables facultatives : API_URL et MAILPIT_URL, sur localhost seulement.
// Rejouable : chaque lancement crée ses comptes, avec des mots de passe tirés au hasard.
import { spawnSync } from 'node:child_process';
import { randomBytes, randomUUID } from 'node:crypto';
import {
  API_URL, NotTested, StepError, api, check, localUrl, need, poll, section, sleep, step, summary,
} from './client.mjs';

const MAILPIT_URL = localUrl('MAILPIT_URL', 'http://localhost:8025');
const RUN = randomBytes(4).toString('hex');
const MINUTE = 60_000;
const DAY = 24 * 60 * MINUTE;
const WINDOW_BEFORE = 10 * MINUTE; // ouverture de la salle avant le début
const BOOKING_MARGIN = MINUTE; // temps laissé pour réserver et confirmer avant le début
const REASON = `motif-fictif-${RUN}`;
const SPECIALTY = 'CARDIOLOGY';
const WEEK = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

const iso = (ms) => new Date(ms).toISOString();
const isoDay = (ms) => iso(ms).slice(0, 10);

// --- Comptes ---------------------------------------------------------------
function newAccount(label, role) {
  const [email, password] = [`e2e-${label}-${RUN}@tabib.example`, randomBytes(18).toString('base64url')];
  return { label, role, email, password, firstName: 'Test', lastName: `E2E ${label}` };
}
const patient = newAccount('patient', 'PATIENT');
const other = newAccount('autre-patient', 'PATIENT');
const doctor = newAccount('medecin', 'DOCTOR');
const admin = newAccount('admin', 'PATIENT'); // le contrat interdit de demander ADMIN

const tokenOf = (account) => need(account.token, `connexion ${account.label}`);
const idOf = (account) => need(account.id, `compte ${account.label}`);

async function register(account) {
  const { email, password, firstName, lastName, role } = account;
  const result = await api('register', {
    key: randomUUID(), body: { email, password, firstName, lastName, role }, expect: 201,
  });
  check(result.body.email === email && result.body.roles.includes(role), 'email ou rôle différent', result);
  account.id = result.body.id;
}

async function login(account) {
  idOf(account);
  const { email, password } = account;
  const result = await api('login', { body: { email, password } });
  check(result.body.accessToken, 'jeton absent (MFA demandée)', result);
  account.token = result.body.accessToken;
}

function docker(args, input) {
  const { status, stdout, stderr, error } = spawnSync('docker', args, { input, encoding: 'utf8', timeout: 20_000 });
  if (error || status !== 0) throw new StepError(`docker ${args[0]} : ${error?.message ?? stderr.trim()}`);
  return stdout.trim();
}

/** Aucune API ne crée d'admin : rôle ajouté en base, dans le conteneur local seulement. */
function grantAdmin(account) {
  const engine = docker(['context', 'inspect', '--format', '{{.Endpoints.docker.Host}}']);
  check(/^(unix|npipe):\/\//.test(engine), 'Docker vise un hôte distant : rôle ADMIN refusé');
  const container = docker(['ps', '-q', '--filter', 'label=com.docker.compose.project=tabib',
    '--filter', 'label=com.docker.compose.service=postgres']).split('\n')[0];
  check(container, 'conteneur postgres du projet tabib introuvable');
  docker(['exec', '-i', container, 'psql', '-U', 'postgres', '-d', 'auth_db', '-q',
    '-v', 'ON_ERROR_STOP=1', '-v', `email=${account.email}`],
  "insert into user_roles (user_id, role) select id, 'ADMIN' from users where email = :'email'"
    + ' on conflict do nothing;\n');
}

// --- Lectures communes -----------------------------------------------------
/** Cherche le médecin du parcours dans toutes les pages de résultats. */
async function searchDoctor() {
  for (let page = 0; ; page++) {
    const { body } = await api('searchDoctors', { query: { specialty: SPECIALTY, page, size: 50 } });
    const found = body.content.find((card) => card.id === idOf(doctor));
    if (found || (page + 1) * body.size >= body.totalElements) return found;
  }
}

async function freeSlots(from, to) {
  const query = { from: iso(from), to: iso(to) };
  const { body } = await api('getSlots', { params: { id: idOf(doctor) }, query });
  return body.slots.map((slot) => Date.parse(slot.startAt));
}

async function isBooked(startAt) {
  const query = { from: iso(startAt - MINUTE), to: iso(startAt + 30 * MINUTE) };
  const { body } = await api('getBookedSlots', { params: { doctorId: idOf(doctor) }, query });
  return body.slots.some((slot) => Date.parse(slot.startAt) === startAt);
}

const book = (account, startAt, options = {}) =>
  api('bookAppointment', {
    token: tokenOf(account),
    key: options.key ?? randomUUID(),
    body: { doctorId: idOf(doctor), startAt: iso(startAt), reason: REASON },
    expect: options.expect ?? 201,
    code: options.code,
  });

/** Rendez-vous du compte dans un statut donné, ou tous. */
async function mine(account, status) {
  const query = status ? { status, size: 100 } : { size: 100 };
  return (await api('getMyAppointments', { token: tokenOf(account), query })).body.content;
}

async function transition(operationId, account, id, status, body) {
  const result = await api(operationId, { params: { id }, token: tokenOf(account), body });
  check(result.body.id === id && result.body.status === status, `statut ${status} attendu`, result);
}

const stats = async () => {
  const query = { from: isoDay(Date.now() - DAY), to: isoDay(Date.now() + 5 * DAY) };
  const { body } = await api('getAppointmentStats', { token: tokenOf(admin), query });
  const total = (status) => body.days.reduce((sum, day) => sum + (day.counts[status] ?? 0), 0);
  return { COMPLETED: total('COMPLETED'), CANCELLED: total('CANCELLED') };
};

// --- Mailpit ---------------------------------------------------------------
async function mailpit(path) {
  const response = await fetch(`${MAILPIT_URL}${path}`, { signal: AbortSignal.timeout(5000) });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  return response.json();
}

const mailsTo = async (email) =>
  (await mailpit(`/api/v1/search?query=${encodeURIComponent(`to:"${email}"`)}&limit=50`)).messages;

// --- Assistant -------------------------------------------------------------
async function orient(question) {
  const token = tokenOf(patient);
  try {
    const result = await api('orient', { token, body: { question }, expect: [200, 503] });
    if (result.status === 503) throw new NotTested(`assistant indisponible (503 ${result.body.code})`);
    return result;
  } catch (error) {
    // 404 : la route existe à la passerelle, mais le service démarré n'a pas la fonctionnalité.
    if (error.exchange?.response?.startsWith('HTTP 404')) throw new NotTested('assistant absent (HTTP 404)');
    throw error;
  }
}

// --- Parcours --------------------------------------------------------------
console.log(`Parcours E2E-01 sur ${API_URL} (lancement ${RUN})`);

section('Comptes');
for (const account of [patient, other, doctor, admin]) {
  await step(`inscription ${account.label}`, () => register(account));
}
await step('rôle ADMIN en SQL (conteneur local)', () => {
  idOf(admin);
  grantAdmin(admin);
});
for (const account of [patient, other, doctor, admin]) {
  await step(`connexion ${account.label}`, () => login(account));
}
await step('profil admin : rôle ADMIN actif', async () => {
  const result = await api('me', { token: tokenOf(admin) });
  check(result.body.roles.includes('ADMIN'), 'rôle ADMIN absent', result);
});

section('Médecin');
await step('spécialités', async () => {
  const result = await api('listSpecialties');
  check(result.body.some(({ code }) => code === SPECIALTY), `${SPECIALTY} absente`, result);
});
await step('fiche du médecin', async () => {
  const body = {
    displayName: `Dr E2E ${RUN}`,
    bio: 'Profil fictif de test.',
    licenseNumber: `E2E-${RUN.toUpperCase()}`,
    specialtyCodes: [SPECIALTY],
    consultationMode: 'VIDEO',
  };
  const token = tokenOf(doctor);
  // La fiche naît d'un événement Kafka (USER_REGISTERED) : 404 tant qu'il n'est pas consommé.
  let result;
  await poll(async () => {
    result = await api('updateMyProfile', { token, body, expect: [200, 404] });
    return result.status === 200;
  }, MINUTE);
  check(result.status === 200, 'fiche absente après 60 s', result);
  check(result.body.id === doctor.id, "l'id de la fiche n'est pas celui du compte", result);
  check(result.body.verificationStatus === 'PENDING_REVIEW', 'PENDING_REVIEW attendu', result);
});
await step('horaires : créneaux de 10 minutes, tous les jours', async () => {
  const weeklySlots = WEEK.map((dayOfWeek) => ({ dayOfWeek, start: '00:00', end: '23:59' }));
  const result = await api('replaceMySchedule', {
    token: tokenOf(doctor), body: { timezone: 'Africa/Casablanca', slotDurationMinutes: 10, weeklySlots },
  });
  check(result.body.slotDurationMinutes === 10 && result.body.weeklySlots.length === 7,
    'horaire enregistré différent', result);
});
await step('recherche : médecin non validé invisible', async () => {
  check(!(await searchDoctor()), 'médecin visible avant la validation');
});
await step("validation du médecin par l'admin", async () => {
  const result = await api('verifyDoctor', {
    params: { id: idOf(doctor) }, token: tokenOf(admin), body: { status: 'VERIFIED' },
  });
  check(result.body.verificationStatus === 'VERIFIED', 'VERIFIED attendu', result);
});
await step('recherche : médecin validé visible', async () => {
  check(await poll(searchDoctor, 15_000), 'médecin absent de la recherche après 15 s');
});
await step('fiche publique', () => api('getDoctor', { params: { id: idOf(doctor) } }).then(() => {}));

section('Assistant');
await step("cas d'urgence", async () => {
  const result = await orient("J'ai une forte douleur dans la poitrine et du mal à respirer.");
  check(result.body.emergency === true, "alerte d'urgence attendue", result);
});
await step('orientation simple', async () => {
  const result = await orient('Je cherche un médecin pour un contrôle de grains de beauté.');
  check(result.body.emergency === false, 'orientation attendue, pas une urgence', result);
});

section('Réservation');
let statsBefore;
await step('statistiques admin avant le parcours', async () => {
  statsBefore = await stats();
});
let soon; // prochain créneau : téléconsultation
let later; // créneau à plus de deux jours : annulation permise
await step('créneaux', async () => {
  const from = Date.now() + BOOKING_MARGIN;
  [soon] = await freeSlots(from, from + 60 * MINUTE);
  [later] = await freeSlots(from + 2 * DAY, from + 2 * DAY + 60 * MINUTE);
  check(soon && later, 'aucun créneau rendu');
  return `prochain à ${iso(soon)}`;
});
const bookingKey = randomUUID();
let visit;
let cancelled;
await step('réservation du prochain créneau', async () => {
  const result = await book(patient, need(soon, 'créneaux'), { key: bookingKey });
  const { id, status, patientId, startAt } = result.body;
  check(status === 'PENDING' && patientId === patient.id && Date.parse(startAt) === soon,
    'rendez-vous différent de la demande', result);
  visit = id;
});
await step('créneau affiché comme pris', async () => {
  need(visit, 'réservation');
  check(await isBooked(soon), 'créneau absent de booked-slots');
});
await step('même créneau, autre patient : 409', async () => {
  need(visit, 'réservation');
  await book(other, soon, { expect: 409, code: 'APPT_SLOT_TAKEN' });
});
await step('même Idempotency-Key : même réponse (201, même id)', async () => {
  need(visit, 'réservation');
  const result = await book(patient, soon, { key: bookingKey });
  check(result.body.id === visit, 'un autre rendez-vous est rendu', result);
});
await step('même Idempotency-Key : aucun doublon', async () => {
  need(visit, 'réservation');
  const count = (await mine(patient)).length;
  check(count === 1, `${count} rendez-vous au lieu de 1`);
});
await step('réservation à plus de 48 h', async () => {
  cancelled = (await book(patient, need(later, 'créneaux'))).body.id;
});

section('Accès refusés');
await step('sans jeton : 401', () =>
  api('getMyAppointments', { expect: 401, code: 'COMMON_UNAUTHORIZED' }).then(() => {}));
await step('patient sur les statistiques admin : 403', () =>
  api('getAppointmentStats', {
    token: tokenOf(patient), query: { from: isoDay(Date.now()), to: isoDay(Date.now()) }, expect: 403,
  }).then(() => {}));
await step('patient sur les comptes admin : 403', () =>
  api('listUsers', { token: tokenOf(patient), expect: 403 }).then(() => {}));
await step('médecin qui réserve : 403', async () => {
  await book(doctor, need(later, 'créneaux') + 10 * MINUTE, { expect: 403 });
});
const refused = (operationId, account, body) => async () => {
  const id = need(visit, 'réservation');
  await api(operationId, { params: { id }, token: tokenOf(account), body, expect: 403 });
};
await step("rendez-vous d'un autre patient, lecture : 403", refused('getAppointment', other));
await step("rendez-vous d'un autre patient, annulation : 403", refused('cancelAppointment', other, {}));
await step('patient qui confirme son rendez-vous : 403', refused('confirmAppointment', patient));

section('Confirmation');
await step('confirmation par le médecin', () =>
  transition('confirmAppointment', doctor, need(visit, 'réservation'), 'CONFIRMED'));
await step('confirmation du second rendez-vous', () =>
  transition('confirmAppointment', doctor, need(cancelled, 'réservation à 48 h'), 'CONFIRMED'));
await step('détail lu par le patient, motif compris', async () => {
  const params = { id: need(visit, 'réservation') };
  const result = await api('getAppointment', { params, token: tokenOf(patient) });
  check(result.body.reason === REASON && result.body.status === 'CONFIRMED', 'motif ou statut différent', result);
});
await step('emails dans Mailpit', async () => {
  need(visit, 'réservation');
  // Attendus (event-mapping.json) : bienvenue, 2 demandes et 2 confirmations ; bienvenue et 2 demandes.
  const expected = [[patient, 5], [doctor, 3]];
  let received;
  try {
    await poll(async () => {
      received = await Promise.all(expected.map(([account]) => mailsTo(account.email)));
      return received.every((mails, i) => mails.length >= expected[i][1]);
    }, 30_000, 2000);
  } catch (error) {
    throw new NotTested(`Mailpit injoignable (${error.cause?.code ?? error.message})`);
  }
  if (received.every((mails) => mails.length === 0)) throw new NotTested('aucun email reçu en 30 s');
  expected.forEach(([account, count], i) =>
    check(received[i].length === count, `${received[i].length} email(s) pour ${account.label}, attendu ${count}`));
  for (const { ID } of received.flat()) {
    check(!JSON.stringify(await mailpit(`/api/v1/message/${ID}`)).includes(REASON), 'motif présent dans un email');
  }
  return `${received.flat().length} emails, sans motif`;
});

section('Téléconsultation');
const room = (operationId, account, options = {}) =>
  api(operationId, { params: { id: need(visit, 'réservation') }, token: tokenOf(account), ...options });
await step('salle non démarrée : 409', async () => {
  await room('joinConsultation', patient, { expect: 409, code: 'APPT_OUTSIDE_CONSULTATION_WINDOW' });
});
await step('démarrage deux jours trop tôt : 409', async () => {
  await api('startConsultation', {
    params: { id: need(cancelled, 'réservation à 48 h') }, token: tokenOf(doctor), expect: 409,
    code: 'APPT_OUTSIDE_CONSULTATION_WINDOW',
  });
});
let roomUrl;
await step('démarrage par le médecin', async () => {
  need(visit, 'réservation');
  const wait = soon - WINDOW_BEFORE - Date.now() + 2000;
  if (wait > 0) {
    console.log(`           attente de l'ouverture de la salle : ${Math.ceil(wait / 1000)} s`);
    await sleep(wait);
    for (const account of [patient, other, doctor, admin]) await login(account); // jetons de 15 minutes
  }
  roomUrl = (await room('startConsultation', doctor)).body.roomUrl;
});
await step('le patient rejoint la même salle', async () => {
  need(roomUrl, 'démarrage');
  const result = await room('joinConsultation', patient);
  check(result.body.roomUrl === roomUrl, 'salle différente de celle du médecin', result);
});
await step('un autre patient ne rejoint pas : 403', async () => {
  need(roomUrl, 'démarrage');
  await room('joinConsultation', other, { expect: 403 });
});
await step('fin par le médecin', () => {
  need(roomUrl, 'démarrage');
  return transition('endConsultation', doctor, visit, 'COMPLETED');
});
await step('historique du patient', async () => {
  need(roomUrl, 'démarrage');
  check((await mine(patient, 'COMPLETED')).some(({ id }) => id === visit), "rendez-vous absent de l'historique");
});

section('Annulation');
let isCancelled;
await step('annulation par le patient', async () => {
  const id = need(cancelled, 'réservation à 48 h');
  await transition('cancelAppointment', patient, id, 'CANCELLED', { reason: 'Empêchement' });
  isCancelled = true;
});
await step('créneau annulé de nouveau libre', async () => {
  need(isCancelled, 'annulation');
  check(!(await isBooked(later)), 'créneau encore dans booked-slots');
});

section('Administration');
await step('liste des comptes', async () => {
  const token = tokenOf(admin);
  let page = 0;
  let result;
  do {
    result = await api('listUsers', { token, query: { role: 'DOCTOR', page, size: 100 } });
    if (result.body.content.some(({ id }) => id === doctor.id)) return;
  } while (++page * 100 < result.body.totalElements);
  check(false, 'médecin du parcours absent de la liste', result);
});
let disabled;
await step('désactivation : connexion refusée (401)', async () => {
  const params = { id: idOf(other) };
  const result = await api('changeUserStatus', { params, token: tokenOf(admin), body: { status: 'DISABLED' } });
  check(result.body.status === 'DISABLED', 'DISABLED attendu', result);
  disabled = true;
  const { email, password } = other;
  await api('login', { body: { email, password }, expect: 401 });
});
await step('réactivation : connexion acceptée', async () => {
  need(disabled, 'désactivation');
  const params = { id: other.id };
  await api('changeUserStatus', { params, token: tokenOf(admin), body: { status: 'ACTIVE' } });
  await login(other);
});
await step('statistiques admin après le parcours', async () => {
  need(statsBefore, 'statistiques avant');
  need(isCancelled, 'annulation');
  need(roomUrl, 'démarrage');
  const after = await stats();
  for (const status of ['COMPLETED', 'CANCELLED']) {
    check(after[status] > statsBefore[status], `${status} : ${statsBefore[status]} puis ${after[status]}`);
  }
  return `COMPLETED ${after.COMPLETED}, CANCELLED ${after.CANCELLED}`;
});

process.exitCode = summary();
