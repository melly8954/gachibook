import { describe, expect, it } from 'vitest';

import { formatSessions } from './sessions';

const NOW = new Date('2027-01-01T00:00:00Z');
/** KST의 날짜와 시각 */
const at = (date: string, time = '14:00') => `${date}T${time}:00+09:00`;

describe('회차 표기 (007 contracts/screens.md 5장)', () => {
  it('단회형은 일시로 적는다', () => {
    expect(formatSessions([at('2027-01-09')], NOW)).toBe('1월 9일 (토) 오후 2:00');
    expect(formatSessions([at('2028-01-09')], NOW)).toBe('2028년 1월 9일 (일) 오후 2:00');
  });

  it('과정형은 회차 수와 날짜를 적고, 시각이 같으면 끝에 한 번만 적는다', () => {
    const sessions = [at('2027-01-04'), at('2027-01-11'), at('2027-01-18'), at('2027-01-25')];
    expect(formatSessions(sessions, NOW)).toBe('4회 · 1/4·1/11·1/18·1/25 오후 2:00');
  });

  it('시각이 다르면 날짜마다 시각을 붙인다', () => {
    const sessions = [at('2027-01-04'), at('2027-01-11', '00:30')];
    expect(formatSessions(sessions, NOW)).toBe('2회 · 1/4 오후 2:00·1/11 오전 12:30');
  });

  it('올해가 아니면 첫 날짜 앞에 연도를 붙인다', () => {
    expect(formatSessions([at('2028-01-04'), at('2028-01-11')], NOW)).toBe('2회 · 2028년 1/4·1/11 오후 2:00');
  });

  it('해가 바뀌는 날짜 앞에 연도를 붙인다', () => {
    const sessions = [at('2027-12-27'), at('2028-01-03'), at('2028-01-10')];
    expect(formatSessions(sessions, NOW)).toBe('3회 · 12/27·2028년 1/3·1/10 오후 2:00');
  });
});
