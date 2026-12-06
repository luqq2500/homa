import { createContext, useContext, useEffect, useMemo, type ReactNode } from 'react';
import en from './messages/en.json';
import { translate, type MessageKey, type MessageParams } from './translate';

type I18n = {
  t: (key: MessageKey, params?: MessageParams) => string;
};

const I18nContext = createContext<I18n | null>(null);

/** The Console is in English only. Its strings still live in a message file, so none sits in the logic. */
export function I18nProvider({ children }: { children: ReactNode }) {
  useEffect(() => {
    document.documentElement.lang = 'en';
  }, []);

  const value = useMemo<I18n>(() => ({ t: (key, params) => translate(en, key, params) }), []);
  return <I18nContext value={value}>{children}</I18nContext>;
}

export function useI18n(): I18n {
  const i18n = useContext(I18nContext);
  if (!i18n) throw new Error('useI18n needs an I18nProvider above it');
  return i18n;
}
