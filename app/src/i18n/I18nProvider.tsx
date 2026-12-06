import { createContext, useContext, useEffect, useMemo, useSyncExternalStore, type ReactNode } from 'react';
import { detectLocale, type Locale } from './locale';
import en from './messages/en.json';
import ms from './messages/ms.json';
import { translate, type MessageKey, type MessageParams, type Messages } from './translate';

const MESSAGES: Record<Locale, Messages> = { en, ms };

type I18n = {
  locale: Locale;
  t: (key: MessageKey, params?: MessageParams) => string;
};

const I18nContext = createContext<I18n | null>(null);

function subscribeToTheDeviceLanguage(onChange: () => void): () => void {
  window.addEventListener('languagechange', onChange);
  return () => window.removeEventListener('languagechange', onChange);
}

const languageOfTheDevice = (): Locale => detectLocale(navigator.languages);

/** What the static export renders before the device is known, so the first paint matches the HTML on every device. */
const beforeTheDeviceIsKnown = (): Locale => 'en';

type Props = {
  children: ReactNode;
  /** Fixes the language, for tests and for a person's own choice. Without it the device's language decides. */
  locale?: Locale;
};

export function I18nProvider({ children, locale: fixed }: Props) {
  // The static export renders in English first; the device's language applies as soon as the app runs.
  const detected = useSyncExternalStore(subscribeToTheDeviceLanguage, languageOfTheDevice, beforeTheDeviceIsKnown);
  const locale = fixed ?? detected;

  useEffect(() => {
    document.documentElement.lang = locale;
  }, [locale]);

  const value = useMemo<I18n>(
    () => ({ locale, t: (key, params) => translate(MESSAGES[locale], key, params) }),
    [locale],
  );
  return <I18nContext value={value}>{children}</I18nContext>;
}

export function useI18n(): I18n {
  const i18n = useContext(I18nContext);
  if (!i18n) throw new Error('useI18n needs an I18nProvider above it');
  return i18n;
}
