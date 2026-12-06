import { describe, expect, it } from 'vitest';
import { detectLocale } from './locale';

describe('detectLocale', () => {
  it('choosesBahasaMalaysiaForAMalaysianDevice', () => {
    expect(detectLocale(['ms-MY', 'en-US'])).toBe('ms');
  });

  it('choosesTheFirstLanguageHomaHas', () => {
    expect(detectLocale(['fr-FR', 'ms', 'en'])).toBe('ms');
    expect(detectLocale(['en-GB', 'ms'])).toBe('en');
  });

  it('fallsBackToEnglish', () => {
    expect(detectLocale(['fr-FR'])).toBe('en');
    expect(detectLocale([])).toBe('en');
  });
});
