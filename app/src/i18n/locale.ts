export const LOCALES = ['en', 'ms'] as const;

export type Locale = (typeof LOCALES)[number];

/** Bahasa Malaysia when it is the first of the person's languages that Homa has, English otherwise. */
export function detectLocale(preferred: readonly string[]): Locale {
  for (const language of preferred) {
    const primary = language.toLowerCase().split('-')[0];
    if (primary === 'ms') return 'ms';
    if (primary === 'en') return 'en';
  }
  return 'en';
}
