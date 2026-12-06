// @vitest-environment node
import { ESLint } from 'eslint';
import { describe, expect, it } from 'vitest';

const eslint = new ESLint({ cwd: process.cwd() });

/** What the architecture rules say when `file` imports `importing`: one message per rule it breaks, none when allowed. */
async function saidAbout(file: string, importing: string): Promise<string[]> {
  const [result] = await eslint.lintText(`import * as it from '${importing}';\nexport { it };\n`, { filePath: file });
  return (result?.messages ?? []).filter((m) => m.ruleId === 'no-restricted-imports').map((m) => m.message);
}

const THROUGH_THE_INDEX = 'from its index';
const GLOBALS_NEVER_IMPORT_FEATURES = 'Global code never imports from features/';
const VENDORS_LIVE_IN_PLATFORM = 'Vendor SDKs live only in platform/';

describe('architecture lint rules', () => {
  describe('everythingIsImportedThroughItsIndex', () => {
    it.each([
      ['src/pages/index.page.tsx', '@/components/ErrorState'],
      ['src/pages/index.page.tsx', '@/i18n'],
      ['src/pages/index.page.tsx', '@/features/chat'],
      ['src/pages/index.page.tsx', '@/features/customer/search'],
      ['src/features/chat/Chat.tsx', '@/features/customer/search'],
      ['src/features/chat/Chat.tsx', '@/components/QueryState'],
      ['src/features/customer/search/Search.tsx', '@/i18n'],
    ])('%s mayImport %s', async (file, importing) => {
      expect(await saidAbout(file, importing)).toEqual([]);
    });

    it.each([
      ['src/pages/index.page.tsx', '@/components/ErrorState/ErrorState'],
      ['src/pages/index.page.tsx', '@/i18n/messages/en.json'],
      ['src/pages/index.page.tsx', '@/features/chat/components/Bubble'],
      ['src/pages/index.page.tsx', '@/features/customer/search/components/Filters'],
      ['src/features/chat/Chat.tsx', '@/features/customer/search/hooks/useSearch'],
      ['src/features/chat/Chat.tsx', '@/components/QueryState/QueryState'],
    ])('%s mayNotImport %s', async (file, importing) => {
      const said = await saidAbout(file, importing);
      expect(said).toHaveLength(1);
      expect(said[0]).toContain(THROUGH_THE_INDEX);
    });
  });

  describe('globalCodeNeverImportsFeatures', () => {
    it.each(['components', 'hooks', 'services', 'contexts', 'utils', 'platform/web', 'i18n'])(
      'src/%s mayNotImportAFeature',
      async (layer) => {
        expect((await saidAbout(`src/${layer}/Thing.ts`, '@/features/chat')).join(' ')).toContain(GLOBALS_NEVER_IMPORT_FEATURES);
        expect((await saidAbout(`src/${layer}/Thing.ts`, '@/features/customer/search')).join(' ')).toContain(GLOBALS_NEVER_IMPORT_FEATURES);
      },
    );

    it.each(['src/features/chat/Chat.tsx', 'src/pages/index.page.tsx'])('%s mayImportAFeature', async (file) => {
      expect(await saidAbout(file, '@/features/report')).toEqual([]);
    });
  });

  describe('vendorSdksLiveOnlyInPlatform', () => {
    it.each(['@capacitor/core', '@capacitor/camera', '@stripe/stripe-js', 'firebase/messaging', '@capacitor-firebase/messaging'])(
      '%s isRefusedOutsidePlatform',
      async (sdk) => {
        for (const file of [
          'src/features/chat/Chat.tsx',
          'src/services/PushService.ts',
          'src/pages/index.page.tsx',
          'src/components/Button/Button.tsx',
        ]) {
          expect((await saidAbout(file, sdk)).join(' ')).toContain(VENDORS_LIVE_IN_PLATFORM);
        }
      },
    );

    it('platformMayImportAVendorSdk', async () => {
      expect(await saidAbout('src/platform/native/PushService.ts', '@capacitor/core')).toEqual([]);
      expect(await saidAbout('src/platform/web/PushService.ts', 'firebase/messaging')).toEqual([]);
    });
  });
});
