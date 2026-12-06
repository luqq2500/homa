import { defineConfig, globalIgnores } from 'eslint/config';
import nextVitals from 'eslint-config-next/core-web-vitals';
import nextTypescript from 'eslint-config-next/typescript';
import architecture from './lint/architecture.mjs';

export default defineConfig([
  ...nextVitals,
  ...nextTypescript,
  ...architecture,
  globalIgnores(['.next/**', 'out/**', 'coverage/**', 'playwright-report/**', 'test-results/**', 'next-env.d.ts', 'src/types/api.ts']),
]);
