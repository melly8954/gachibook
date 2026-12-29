import { toKst } from '../format/dateTime';

export type ScheduleMonth<T> = {
  /** 예: 2027-1 */
  key: string;
  /** 예: 1월. 첫 달은 올해와, 그 뒤는 바로 앞 달과 해가 다르면 연도를 붙인다 */
  name: string;
  schedules: T[];
};

/** 가까운 순의 일정을 첫 회차의 달로 묶은 것. 일정이 없는 달은 두지 않는다 (007 C-03) */
export function groupSchedulesByMonth<T extends { sessions: readonly string[] }>(
  schedules: readonly T[],
  now: Date = new Date(),
): ScheduleMonth<T>[] {
  const months: ScheduleMonth<T>[] = [];
  let shownYear = toKst(now).year;
  for (const schedule of schedules) {
    const { year, month } = toKst(new Date(schedule.sessions[0]!));
    const key = `${year}-${month}`;
    const last = months.at(-1);
    if (last?.key === key) {
      last.schedules.push(schedule);
      continue;
    }
    months.push({ key, name: `${year === shownYear ? '' : `${year}년 `}${month}월`, schedules: [schedule] });
    shownYear = year;
  }
  return months;
}
