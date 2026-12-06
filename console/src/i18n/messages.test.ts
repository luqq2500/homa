import { describe, expect, it } from 'vitest';
import en from './messages/en.json';

type Tree = { [key: string]: string | Tree };

function flatten(tree: Tree, prefix = ''): Record<string, string> {
  return Object.entries(tree).reduce<Record<string, string>>((all, [key, value]) => {
    return typeof value === 'string' ? { ...all, [`${prefix}${key}`]: value } : { ...all, ...flatten(value, `${prefix}${key}.`) };
  }, {});
}

describe('message file', () => {
  it('noMessageIsEmpty', () => {
    expect(Object.entries(flatten(en)).filter(([, message]) => message.trim() === '')).toEqual([]);
  });
});
