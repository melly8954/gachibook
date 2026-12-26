import { formatDateTime, formatTime, toKst } from '../format/dateTime';

/**
 * 일정 한 개의 회차 표기 (007 contracts/screens.md 5장)
 *
 * 회차가 하나면 일시이고, 여럿이면 "4회 · 1/4·1/11·1/18·1/25 오후 2:00"이다. 시각이 다르면 날짜마다 시각을 붙인다.
 */
export function formatSessions(startAts: readonly string[], now: Date = new Date()): string {
  const [first] = startAts;
  if (first !== undefined && startAts.length === 1) {
    return formatDateTime(first, now);
  }
  const times = startAts.map(formatTime);
  const isSameTime = times.every((time) => time === times[0]);
  // 첫 날짜는 올해와, 그 뒤는 바로 앞 날짜와 해를 견줌
  let shownYear = toKst(now).year;
  const dates = startAts.map((startAt, index) => {
    const { year, month, day } = toKst(new Date(startAt));
    const yearPart = year === shownYear ? '' : `${year}년 `;
    shownYear = year;
    return `${yearPart}${month}/${day}${isSameTime ? '' : ` ${times[index]}`}`;
  });
  return `${startAts.length}회 · ${dates.join('·')}${isSameTime ? ` ${times[0]}` : ''}`;
}
