import { describe, expect, it } from 'vitest';
import en from './messages/en.json';
import { translate } from './translate';

describe('translate', () => {
  it('givesTheMessageAtAKey', () => {
    expect(translate(en, 'states.error.retry')).toBe('Try again');
  });

  it('fillsInPlaceholders', () => {
    expect(translate(en, 'status.reported', { status: 'UP' })).toBe('Status reported: UP');
  });

  it('leavesAPlaceholderWhenNoValueIsGiven', () => {
    expect(translate(en, 'status.reported')).toBe('Status reported: {status}');
  });

  it('showsTheKeyWhenTheMessageIsMissing', () => {
    expect(translate(en, 'states.nothing.here' as never)).toBe('states.nothing.here');
  });

  it('showsTheKeyWhenTheKeyNamesAGroupAndNotAMessage', () => {
    expect(translate(en, 'states.error' as never)).toBe('states.error');
  });
});
