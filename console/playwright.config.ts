import { defineConfig } from '@playwright/test';

// Journeys run against a deployed environment (E2E_BASE_URL) or against the static export served locally.
const deployed = process.env.E2E_BASE_URL;

export default defineConfig({
  testDir: './e2e',
  use: { baseURL: deployed ?? 'http://localhost:3001', trace: 'off' },
  webServer: deployed
    ? undefined
    : {
        command: 'npx serve out --listen 3001 --no-clipboard',
        url: 'http://localhost:3001',
        reuseExistingServer: !process.env.CI,
      },
});
