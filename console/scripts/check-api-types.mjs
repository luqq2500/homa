// "Generated types match openapi.yaml" (plan §7): regenerate into a temporary file and compare with the committed one.
import { execFileSync } from 'node:child_process';
import { mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const generated = mkdtempSync(join(tmpdir(), 'homa-api-'));
try {
  const out = join(generated, 'api.ts');
  execFileSync('npx', ['openapi-typescript', '../docs/openapi.yaml', '-o', out], { stdio: 'ignore' });
  if (readFileSync(out, 'utf8') !== readFileSync('src/types/api.ts', 'utf8')) {
    console.error('src/types/api.ts is out of date with docs/openapi.yaml. Regenerate it: npm run api:generate');
    process.exit(1);
  }
  console.log('src/types/api.ts matches docs/openapi.yaml');
} finally {
  rmSync(generated, { recursive: true, force: true });
}
