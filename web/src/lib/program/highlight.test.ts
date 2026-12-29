import { expect, it } from 'vitest';

import { splitMatches } from './highlight';

const marked = (name: string, keyword: string) =>
  splitMatches(name, keyword)
    .map(({ text, isMatch }) => (isMatch ? `[${text}]` : text))
    .join('');

it('검색어의 단어마다 맞는 부분을 찾고, 대소문자를 구분하지 않으며, 기호는 글자로 본다', () => {
  expect(marked('4주 도자기 정규반', '도자기 정규')).toBe('4주 [도자기] [정규]반');
  expect(marked('Clay Studio (A)', 'clay (a)')).toBe('[Clay] Studio [(A)]');
  expect(marked('도자기', '')).toBe('도자기');
});
