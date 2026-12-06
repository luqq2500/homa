import type en from './messages/en.json';

export type Messages = typeof en;

type Leaves<T, Prefix extends string = ''> = {
  [K in keyof T & string]: T[K] extends string ? `${Prefix}${K}` : Leaves<T[K], `${Prefix}${K}.`>;
}[keyof T & string];

/** A dotted path to a string in the message files, checked against the English file. */
export type MessageKey = Leaves<Messages>;

export type MessageParams = Record<string, string | number>;

/** The message at the key with its {placeholders} filled in. A key missing from the file shows as itself. */
export function translate(messages: Messages, key: MessageKey, params: MessageParams = {}): string {
  let found: unknown = messages;
  for (const part of key.split('.')) {
    found = (found as Record<string, unknown> | undefined)?.[part];
  }
  if (typeof found !== 'string') return key;
  return found.replace(/\{(\w+)\}/g, (placeholder, name: string) => String(params[name] ?? placeholder));
}
