import { describe, expect, it } from 'vitest';

import { formatPhone } from './phone';

describe('연락처 표시 (004 research R10)', () => {
  it.each([
    ['01012345678', '010-1234-5678'],
    ['0111234567', '011-123-4567'],
    ['01912345678', '019-1234-5678'],
  ])('%s → %s', (stored, expected) => {
    expect(formatPhone(stored)).toBe(expected);
  });
});
