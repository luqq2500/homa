// The lint rules of plan §7 for the frontends: no deep imports past index.ts, no features/ import from global code,
// and no vendor SDK outside platform/. lint/architecture.test.ts proves each rule against good and bad imports.

/** Features nest at most two levels: features/<group>/<feature>, or a flat features/<feature>. */
const FEATURE_GROUPS = ['customer', 'provider'];

/** Global layers are domain-agnostic: they never import a feature. */
const GLOBAL_LAYERS = ['components', 'constants', 'contexts', 'guards', 'hooks', 'i18n', 'layouts', 'platform', 'services', 'store', 'styles', 'types', 'utils'];

/** Vendor SDKs live only in platform/, behind interfaces in services/. Add the identity and SMS vendors' packages when chosen. */
const VENDOR_SDKS = ['@capacitor/*', '@capacitor-community/*', '@capacitor-firebase/*', '@stripe/*', '@firebase/*', 'firebase', 'firebase/*'];

const deepImports = [
  {
    group: ['@/components/*/*', '@/i18n/*'],
    message: 'Import a component or boundary from its index (@/components/Name), not from inside it.',
  },
  {
    // A feature's index.ts is the only way in: features/<feature> or features/<group>/<feature>.
    group: [
      '@/features/*/*',
      ...FEATURE_GROUPS.map((group) => `!@/features/${group}/*`),
      ...FEATURE_GROUPS.map((group) => `@/features/${group}/*/*`),
    ],
    message: "Import a feature from its index.ts, not from inside it.",
  },
];

const noFeatures = {
  group: ['@/features', '@/features/**'],
  message: 'Global code never imports from features/. Promote the code to a global layer, or move the caller into a feature.',
};

const noVendors = {
  group: VENDOR_SDKS,
  message: 'Vendor SDKs live only in platform/, behind an interface in services/.',
};

const restrict = (...patterns) => ({ 'no-restricted-imports': ['error', { patterns }] });

const architecture = [
  { files: ['src/**/*.{ts,tsx}'], rules: restrict(...deepImports, noVendors) },
  { files: GLOBAL_LAYERS.map((layer) => `src/${layer}/**/*.{ts,tsx}`), rules: restrict(...deepImports, noVendors, noFeatures) },
  { files: ['src/platform/**/*.{ts,tsx}'], rules: restrict(...deepImports, noFeatures) },
];

export default architecture;
