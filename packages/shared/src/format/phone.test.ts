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

describe('지역 번호와 070 표시 (005 research R10)', () => {
  it.each([
    ['021234567', '02-123-4567'],
    ['0212345678', '02-1234-5678'],
    ['0311234567', '031-123-4567'],
    ['03112345678', '031-1234-5678'],
    ['07012345678', '070-1234-5678'],
  ])('%s → %s', (stored, expected) => {
    expect(formatPhone(stored)).toBe(expected);
  });
});
