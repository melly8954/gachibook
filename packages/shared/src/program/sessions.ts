import { formatDateTime, formatDay, formatTime, formatWeekday, toKst } from '../format/dateTime';

const DAY_MS = 24 * 60 * 60 * 1000;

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

/**
 * 과정형 일정의 요약. 예: 4회 · 매주 월요일 · 1월 25일까지 (007 contracts/screens.md 5장)
 *
 * 간격이 일주일로 같지 않으면 요일을 적지 않는다. 회차가 하나면 null이다.
 */
export function sessionSummary(startAts: readonly string[], now: Date = new Date()): string | null {
  const [first] = startAts;
  const last = startAts.at(-1);
  if (first === undefined || last === undefined || startAts.length === 1) {
    return null;
  }
  const days = startAts.map((startAt) => {
    const { year, month, day } = toKst(new Date(startAt));
    return Date.UTC(year, month - 1, day) / DAY_MS;
  });
  const isWeekly = days.every((day, index) => index === 0 || day - days[index - 1]! === 7);
  return [`${startAts.length}회`, isWeekly && `매주 ${formatWeekday(first)}요일`, `${formatDay(last, now)}까지`]
    .filter(Boolean)
    .join(' · ');
}

export type SessionMonth = {
  /** 예: 1월. 올해가 아니면 연도를 붙인다 */
  name: string;
  /** `order`는 전체 회차에서 0부터 센 순서 */
  sessions: { order: number; label: string }[];
};

/**
 * 모든 회차의 날짜를 월별로 묶은 것 (007 contracts/screens.md 5장)
 *
 * 시각이 모두 같으면 `time`에 한 번만 주고, 다르면 null로 두고 날짜마다 붙인다.
 */
export function groupSessionsByMonth(
  startAts: readonly string[],
  now: Date = new Date(),
): { time: string | null; months: SessionMonth[] } {
  const times = startAts.map(formatTime);
  const time = times.every((value) => value === times[0]) ? (times[0] ?? null) : null;
  const months: SessionMonth[] = [];
  startAts.forEach((startAt, order) => {
    const { year, month, day } = toKst(new Date(startAt));
    const name = `${year === toKst(now).year ? '' : `${year}년 `}${month}월`;
    const label = `${day}일 (${formatWeekday(startAt)})${time === null ? ` ${times[order]}` : ''}`;
    const last = months.at(-1);
    if (last?.name === name) {
      last.sessions.push({ order, label });
    } else {
      months.push({ name, sessions: [{ order, label }] });
    }
  });
  return { time, months };
}
