// Vérifie les contrats (contracts/) : schémas JSON valides, exemples acceptés, contre-exemples refusés,
// références OpenAPI résolues. Lancé par `npm run contracts`, le hook pre-commit et la CI.
import { readFileSync, readdirSync, statSync, existsSync } from 'node:fs';
import { join, dirname, resolve, relative } from 'node:path';
import Ajv2020 from 'ajv/dist/2020.js';
import addFormats from 'ajv-formats';
import { parse } from 'yaml';

const ROOT = 'contracts';
const files = (dir) =>
  readdirSync(dir).flatMap((f) => {
    const p = join(dir, f);
    return statSync(p).isDirectory() ? files(p) : [p];
  });
const json = (p) => JSON.parse(readFileSync(p, 'utf8'));

const ajv = new Ajv2020({ strict: true, strictTypes: false, strictRequired: false, allErrors: true });
addFormats(ajv);

const schemas = files(ROOT).filter((f) => f.endsWith('.schema.json'));
const byName = new Map();
for (const f of schemas) {
  ajv.addSchema(json(f));
  byName.set(f.split('/').pop().replace('.schema.json', ''), json(f).$id);
}

let errors = 0;
const fail = (msg) => {
  errors++;
  console.error(`✖ ${msg}`);
};

for (const kind of ['valid', 'invalid']) {
  const dir = join(ROOT, 'examples', kind);
  if (!existsSync(dir)) continue;
  for (const f of files(dir)) {
    const schemaName = relative(dir, f).split('/')[0];
    const id = byName.get(schemaName);
    if (!id) {
      fail(`${f} : aucun schéma ${schemaName}.schema.json`);
      continue;
    }
    const ok = ajv.validate(id, json(f));
    if (kind === 'valid' && !ok) fail(`${f} devrait être accepté : ${ajv.errorsText()}`);
    if (kind === 'invalid' && ok) fail(`${f} devrait être refusé par ${schemaName}`);
  }
}

// Chaque $ref vers un fichier, dans les schémas et les OpenAPI, doit exister.
const refs = (node, out = []) => {
  if (Array.isArray(node)) node.forEach((n) => refs(n, out));
  else if (node && typeof node === 'object')
    for (const [k, v] of Object.entries(node)) k === '$ref' && typeof v === 'string' ? out.push(v) : refs(v, out);
  return out;
};
for (const f of files(ROOT).filter((x) => /\.(ya?ml|json)$/.test(x))) {
  const doc = f.endsWith('.json') ? json(f) : parse(readFileSync(f, 'utf8'));
  for (const r of refs(doc)) {
    const path = r.split('#')[0];
    if (path && !path.startsWith('http') && !existsSync(resolve(dirname(f), path))) fail(`${f} : $ref introuvable ${r}`);
  }
}

// Codes d'erreur : format SERVICE_CAUSE et unicité.
const codes = (existsSync(join(ROOT, 'errors')) ? files(join(ROOT, 'errors')) : []).flatMap((f) => json(f).codes.map((c) => c.code));
codes.filter((c, i) => codes.indexOf(c) !== i).forEach((c) => fail(`code d'erreur en double : ${c}`));
codes.filter((c) => !/^[A-Z]+(_[A-Z]+)+$/.test(c)).forEach((c) => fail(`code d'erreur mal formé : ${c}`));

const valid = existsSync(join(ROOT, 'examples/valid')) ? files(join(ROOT, 'examples/valid')).length : 0;
const invalid = existsSync(join(ROOT, 'examples/invalid')) ? files(join(ROOT, 'examples/invalid')).length : 0;
if (errors) {
  console.error(`\n${errors} problème(s) dans les contrats.`);
  process.exit(1);
}
console.log(`Contrats OK : ${schemas.length} schémas, ${valid} exemples acceptés, ${invalid} contre-exemples refusés.`);
