import type { CapacitorConfig } from '@capacitor/cli';

// The native shell around the static export (plan §4.1, D8). The app ID is provisional: it is permanent once a store
// has it, so the founder confirms Homa's store identifiers before the first submission (plan §6, Phase 9).
const config: CapacitorConfig = {
  appId: 'com.homa.app',
  appName: 'Homa',
  webDir: 'out',
};

export default config;
