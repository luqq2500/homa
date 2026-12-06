import { describe, expect, it } from 'vitest';
import en from './messages/en.json';
import ms from './messages/ms.json';

type Tree = { [key: string]: string | Tree };

function flatten(tree: Tree, prefix = ''): Record<string, string> {
  return Object.entries(tree).reduce<Record<string, string>>((all, [key, value]) => {
    return typeof value === 'string' ? { ...all, [`${prefix}${key}`]: value } : { ...all, ...flatten(value, `${prefix}${key}.`) };
  }, {});
}

const placeholders = (message: string) => (message.match(/\{\w+\}/g) ?? []).sort();

describe('message files', () => {
  const english = flatten(en);
  const malay = flatten(ms);

  it('bothLanguagesHaveTheSameMessages', () => {
    expect(Object.keys(malay).sort()).toEqual(Object.keys(english).sort());
  });

  it('noMessageIsEmpty', () => {
    expect(Object.entries({ ...english }).filter(([, message]) => message.trim() === '')).toEqual([]);
    expect(Object.entries({ ...malay }).filter(([, message]) => message.trim() === '')).toEqual([]);
  });

  it('bothLanguagesFillInTheSamePlaceholders', () => {
    for (const [key, message] of Object.entries(english)) {
      expect(placeholders(malay[key] ?? ''), key).toEqual(placeholders(message));
    }
  });
});
