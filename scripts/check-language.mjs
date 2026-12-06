// Homa's language gate (plan §4.4, §7): code and copy never call a provider a "pro".
// Run from the repo root: node scripts/check-language.mjs. Tests: node --test scripts/
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

/** Where code and copy live. Message files sit inside these. */
export const SOURCE_ROOTS = ['backend/src', 'app/src', 'console/src'];

const SKIPPED_FOLDERS = new Set(['node_modules', '.next', 'out', 'target']);
const TEXT_FILES = /\.(java|ts|tsx|js|mjs|json|css|sql|ya?ml|properties|txt|md|html)$/;
const FORBIDDEN = /\bpros\b/i;

function* filesUnder(folder) {
  for (const name of readdirSync(folder)) {
    if (SKIPPED_FOLDERS.has(name)) continue;
    const path = join(folder, name);
    if (statSync(path).isDirectory()) yield* filesUnder(path);
    else if (TEXT_FILES.test(name)) yield path;
  }
}

/** Every line under the given folders that uses a forbidden word, as "path:line: text". */
export function findViolations(folders, base = '.') {
  const found = [];
  for (const folder of folders) {
    let root;
    try {
      root = join(base, folder);
      statSync(root);
    } catch {
      continue; // a project that doesn't exist yet has nothing to check
    }
    for (const file of filesUnder(root)) {
      readFileSync(file, 'utf8')
        .split('\n')
        .forEach((line, index) => {
          if (FORBIDDEN.test(line)) found.push(`${relative(base, file)}:${index + 1}: ${line.trim()}`);
        });
    }
  }
  return found;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const violations = findViolations(SOURCE_ROOTS);
  if (violations.length > 0) {
    console.error('Homa never calls providers "pros". Say "provider" (or "owner" or "helper"):\n' + violations.join('\n'));
    process.exit(1);
  }
  console.log('Language check passed: no "pros" in code or copy.');
}
