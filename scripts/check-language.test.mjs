import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { afterEach, beforeEach, describe, it } from 'node:test';
import { findViolations } from './check-language.mjs';

describe('language check', () => {
  let base;
  const write = (path, text) => {
    mkdirSync(join(base, path, '..'), { recursive: true });
    writeFileSync(join(base, path), text);
  };

  beforeEach(() => {
    base = mkdtempSync(join(tmpdir(), 'homa-language-'));
  });
  afterEach(() => rmSync(base, { recursive: true, force: true }));

  it('passesCodeAndCopyThatSayProvider', () => {
    write('app/src/messages/en.json', '{"title": "Find a provider"}');
    write('backend/src/main/java/Provider.java', 'class Provider {}');

    assert.deepEqual(findViolations(['app/src', 'backend/src'], base), []);
  });

  it('flagsProsInCopyWithItsFileAndLine', () => {
    write('app/src/messages/en.json', '{\n  "title": "Book the best Pros near you"\n}');

    assert.deepEqual(findViolations(['app/src'], base), ['app/src/messages/en.json:2: "title": "Book the best Pros near you"']);
  });

  it('flagsProsInCodeInAnyOfTheFolders', () => {
    write('backend/src/main/java/Search.java', '// show the pros first\nclass Search {}');
    write('console/src/pages/index.page.tsx', 'const pros = [];');

    const found = findViolations(['backend/src', 'console/src'], base);

    assert.equal(found.length, 2);
  });

  it('doesNotFlagWordsThatOnlyContainPros', () => {
    write('app/src/a.ts', 'const prospect = 1; const approstrophe = 2; const improvements = 3;');

    assert.deepEqual(findViolations(['app/src'], base), []);
  });

  it('ignoresGeneratedAndInstalledFolders', () => {
    write('app/src/node_modules/lib/index.js', 'pros');
    write('app/src/.next/chunk.js', 'pros');

    assert.deepEqual(findViolations(['app/src'], base), []);
  });

  it('skipsAProjectThatDoesNotExistYet', () => {
    assert.deepEqual(findViolations(['console/src'], base), []);
  });
});
