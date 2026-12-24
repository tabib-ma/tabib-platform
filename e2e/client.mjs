// Outils du parcours E2E : contrats, appels HTTP et affichage des étapes.
// Contrats : contracts/openapi/*.yaml et les schémas de contracts/http/.
import { readFileSync, readdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import Ajv2020 from 'ajv/dist/2020.js';
import addFormats from 'ajv-formats';
import { parse } from 'yaml';

const CONTRACTS = join(dirname(fileURLToPath(import.meta.url)), '..', 'contracts');
const TIMEOUT_MS = 20_000;

/** Lit une URL dans l'environnement. Le parcours crée un ADMIN en SQL : localhost seulement. */
export function localUrl(name, fallback) {
  const url = URL.parse(process.env[name] || fallback);
  if (!url || url.protocol !== 'http:' || url.hostname !== 'localhost' || url.username) {
    console.error(`ERREUR : ${name} doit viser http://localhost (parcours réservé à la plateforme locale).`);
    process.exit(1);
  }
  return url.origin;
}

export const API_URL = localUrl('API_URL', 'http://localhost:8080');

// --- Contrats --------------------------------------------------------------
const ajv = new Ajv2020({ strict: true, strictTypes: false, strictRequired: false, allErrors: true });
addFormats(ajv);
const readJson = (path) => JSON.parse(readFileSync(path, 'utf8'));
for (const file of readdirSync(join(CONTRACTS, 'http'), { recursive: true })) {
  if (file.endsWith('.schema.json')) ajv.addSchema(readJson(join(CONTRACTS, 'http', file)));
}

/** operationId → { method, path, operation, document } */
const operations = new Map();
for (const file of readdirSync(join(CONTRACTS, 'openapi'))) {
  const document = parse(readFileSync(join(CONTRACTS, 'openapi', file), 'utf8'));
  for (const [path, item] of Object.entries(document.paths)) {
    for (const [method, operation] of Object.entries(item)) {
      if (operation.operationId) operations.set(operation.operationId, { method, path, operation, document });
    }
  }
}

function checkContract({ operation, document }, response) {
  let documented = operation.responses[response.status];
  if (documented?.$ref) documented = document.components.responses[documented.$ref.split('/').pop()];
  if (!documented) return `statut ${response.status} absent du contrat`;
  if (!documented.content) return response.text ? 'corps inattendu' : null;
  const media = documented.content[response.type];
  if (!media) return `type « ${response.type} » absent du contrat`;
  const validate = ajv.getSchema(readJson(join(CONTRACTS, 'openapi', media.schema.$ref)).$id);
  // GET /api/specialties : le contrat annonce un tableau et donne le schéma d'un élément.
  const isList = documented.description.startsWith('Liste (tableau');
  if (isList && !Array.isArray(response.body)) return 'tableau attendu';
  for (const value of isList ? response.body : [response.body]) {
    if (!validate(value)) return ajv.errorsText(validate.errors);
  }
  return null;
}

// --- Appels ----------------------------------------------------------------
const SECRET_FIELDS = new Set(['password', 'accessToken', 'mfaToken']);
const mask = (body) => JSON.stringify(body, (key, value) => (SECRET_FIELDS.has(key) ? '***' : value));

/** Échec d'une étape, avec la requête et la réponse en cause (secrets masqués). */
export class StepError extends Error {
  constructor(message, exchange) {
    super(message);
    this.exchange = exchange;
  }
}

/** Étape impossible à jouer : ni OK, ni KO. */
export class NotTested extends Error {}

/**
 * Appelle une opération du contrat et valide la réponse contre son schéma.
 * expect : statut ou liste de statuts attendus ; code : code d'erreur attendu.
 */
export async function api(operationId, options = {}) {
  const { params = {}, query, token, body, key, expect = 200, code } = options;
  const target = operations.get(operationId);
  const path = target.path.replace(/\{(\w+)\}/g, (_, name) => encodeURIComponent(params[name]));
  const url = new URL(path, API_URL);
  for (const [name, value] of Object.entries(query ?? {})) url.searchParams.set(name, value);
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (key) headers['Idempotency-Key'] = key;
  if (body) headers['Content-Type'] = 'application/json';
  const method = target.method.toUpperCase();
  const request = `${method} ${url.pathname}${url.search}${body ? ` ${mask(body)}` : ''}`;

  let response;
  try {
    const raw = await fetch(url, {
      method,
      headers,
      body: body && JSON.stringify(body),
      redirect: 'error',
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
    const text = await raw.text();
    const type = (raw.headers.get('content-type') ?? '').split(';')[0];
    response = { status: raw.status, type, text };
  } catch (error) {
    throw new StepError(`pas de réponse (${error.cause?.code ?? error.name})`, { request });
  }
  try {
    response.body = response.text ? JSON.parse(response.text) : undefined;
  } catch {
    response.body = undefined;
  }
  const shown = response.body === undefined ? response.text : mask(response.body);
  const exchange = { request, response: `HTTP ${response.status} ${shown}`.slice(0, 1500) };

  const expected = [expect].flat();
  if (!expected.includes(response.status)) {
    throw new StepError(`HTTP ${response.status}, attendu ${expected.join(' ou ')}`, exchange);
  }
  const violation = checkContract(target, response);
  if (violation) throw new StepError(`réponse non conforme au contrat : ${violation}`, exchange);
  if (code && response.body.code !== code) {
    throw new StepError(`code ${response.body.code}, attendu ${code}`, exchange);
  }
  return { status: response.status, body: response.body, exchange };
}

/** Vérifie une règle métier sur une réponse déjà conforme au contrat. */
export function check(condition, message, result) {
  if (!condition) throw new StepError(message, result?.exchange);
}

export const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/** Relance action jusqu'à une valeur vraie, ou rend undefined après timeoutMs. */
export async function poll(action, timeoutMs, intervalMs = 1000) {
  const deadline = Date.now() + timeoutMs;
  for (;;) {
    const value = await action();
    if (value) return value;
    if (Date.now() >= deadline) return undefined;
    await sleep(intervalMs);
  }
}

// --- Étapes ----------------------------------------------------------------
const totals = { OK: 0, KO: 0, 'NON TESTÉ': 0 };

function report(status, name, detail) {
  totals[status]++;
  console.log(`${status.padEnd(9)}  ${name}${detail ? ` — ${detail}` : ''}`);
}

export const section = (title) => console.log(`\n${title}`);

/** Joue une étape. La valeur texte rendue par action est affichée à côté du OK. */
export async function step(name, action) {
  try {
    const detail = await action();
    report('OK', name, typeof detail === 'string' ? detail : '');
  } catch (error) {
    if (error instanceof NotTested) return report('NON TESTÉ', name, error.message);
    report('KO', name, error.message);
    if (error.exchange) {
      console.log(`           requête : ${error.exchange.request}`);
      if (error.exchange.response) console.log(`           réponse : ${error.exchange.response}`);
    }
  }
}

/** Rend une donnée produite par une étape précédente ; sans elle, l'étape n'est pas testée. */
export function need(value, label) {
  if (value === undefined) throw new NotTested(`dépend d'une étape en échec (${label})`);
  return value;
}

/** Affiche le total et rend le code de sortie. */
export function summary() {
  const { OK, KO, 'NON TESTÉ': skipped } = totals;
  console.log(`\nTotal : ${OK + KO + skipped} étapes, ${OK} OK, ${KO} KO, ${skipped} NON TESTÉ`);
  return KO > 0 ? 1 : 0;
}
