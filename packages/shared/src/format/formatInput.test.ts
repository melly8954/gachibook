import { describe, expect, it } from 'vitest';

import { formatEdit, formatInput, type InputFormat } from './formatInput';
import { formatPhone } from './phone';

/** 한 글자씩 이어 넣었을 때의 모양 */
const typed = (format: InputFormat, keys: string) =>
  [...keys].map(((text) => (key: string) => (text = formatInput(format, text + key)))(''));

describe('연락처 (ui-design 8장)', () => {
  it('휴대폰 번호는 넣는 대로 하이픈이 붙는다', () => {
    expect(typed('phone', '01012345678')).toEqual([
      '0', '01', '010', '010-1', '010-12', '010-123', '010-1234',
      '010-1234-5', '010-1234-56', '010-1234-567', '010-1234-5678',
    ]);
  });

  it.each(['021234567', '0212345678', '0311234567', '03112345678', '07012345678', '0111234567'])(
    '%s를 다 넣으면 보여 줄 때와 모양이 같다',
    (digits) => {
      expect(typed('phone', digits).at(-1)).toBe(formatPhone(digits));
    },
  );

  it.each([
    ['+82 10-1234-5678', '010-1234-5678'],
    ['+82-2-123-4567', '02-123-4567'],
    ['+82 (0)10 1234 5678', '010-1234-5678'],
    [' 010 1234 5678 ', '010-1234-5678'],
    ['010.1234.5678', '010-1234-5678'],
    ['010-1234-56789', '010-1234-5678'],
    ['02-1234-56789', '02-1234-5678'],
    ['가나다', ''],
  ])('붙여 넣은 %s → %s', (pasted, expected) => {
    expect(formatInput('phone', pasted)).toBe(expected);
  });
});

describe('사업자등록번호, 금액, 인증 코드 (ui-design 8장)', () => {
  it.each([
    ['businessNumber', '1234', '123-4'],
    ['businessNumber', '1234567890', '123-45-67890'],
    ['businessNumber', '123-45-678901', '123-45-67890'],
    ['amount', '45000', '45,000'],
    ['amount', '1,2345', '12,345'],
    ['amount', '05000', '5,000'],
    ['amount', '0', '0'],
    ['amount', '000', '0'],
    ['amount', '45,000원', '45,000'],
    ['amount', '45000.50', '45,000'],
    ['amount', '', ''],
    ['code', '123 456', '123456'],
    ['code', '1234567', '123456'],
    ['code', '１２３', '123'],
  ] as const)('%s: %s → %s', (format, text, expected) => {
    expect(formatInput(format, text)).toBe(expected);
  });
});

describe('커서 자리', () => {
  /** `|`가 커서인 고친 직후의 글자를 서식에 맞춘 결과 */
  const edit = (format: InputFormat, marked: string) => {
    const { text, caret } = formatEdit(format, marked.replace('|', ''), marked.indexOf('|'));
    return `${text.slice(0, caret)}|${text.slice(caret)}`;
  };

  it.each([
    ['phone', '0101|', '010-1|'],
    ['phone', '010-|234-5678', '010|-2345-678'],
    // 하이픈만 지우면 그 앞의 숫자로 옮겨 가 이어서 지울 수 있음
    ['phone', '010|1234-5678', '010|-1234-5678'],
    // 자리가 넘치면 끝의 숫자가 빠져도 커서는 넣은 숫자 뒤에 남음
    ['phone', '010-19|234-5678', '010-19|23-4567'],
    ['phone', '+82 10-1234-5678|', '010-1234-5678|'],
    ['amount', '91|2,345', '91|2,345'],
    ['amount', '1|,345', '1|,345'],
    ['amount', '|2,345', '|2,345'],
    ['amount', '0|45,000', '|45,000'],
    ['amount', '45,000.5|0', '45,000|'],
  ] as const)('%s: %s → %s', (format, before, after) => {
    expect(edit(format, before)).toBe(after);
  });
});
