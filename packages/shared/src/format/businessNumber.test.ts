import { expect, it } from 'vitest';

import { formatBusinessNumber } from './businessNumber';

it('사업자등록번호는 3-2-5자리로 나눠 보인다', () => {
  expect(formatBusinessNumber('1234567890')).toBe('123-45-67890');
});
