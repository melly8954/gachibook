export const KST_OFFSET_MS = 9 * 60 * 60 * 1000;
const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

/** 손님 화면의 일시 표기. 예: 12월 20일 (일) 오후 2:00. 올해가 아니면 연도를 붙인다 (001 FR-005) */
export function formatDateTime(value: string, now: Date = new Date()): string {
  return `${formatDay(value, now)} (${formatWeekday(value)}) ${formatTime(value)}`;
}

/** 손님 화면에서 일시의 날짜만 적는 표기. 예: 12월 20일. 올해가 아니면 연도를 붙인다 (001 FR-005) */
export function formatDay(value: string, now: Date = new Date()): string {
  const { year, month, day } = toKst(new Date(value));
  const yearPart = year === toKst(now).year ? '' : `${year}년 `;
  return `${yearPart}${month}월 ${day}일`;
}

/** 요일 한 글자. 예: 월 */
export function formatWeekday(value: string): string {
  return WEEKDAYS[toKst(new Date(value)).weekday]!;
}

/** 손님 화면의 시각 표기. 예: 오후 2:00 (001 FR-005) */
export function formatTime(value: string): string {
  const { hour, minute } = toKst(new Date(value));
  return `${hour < 12 ? '오전' : '오후'} ${hour % 12 || 12}:${pad(minute)}`;
}

/** 관리 화면의 일시 표기. 예: 2026-12-20 14:00 (001 FR-005) */
export function formatAdminDateTime(value: string): string {
  const { year, month, day, hour, minute } = toKst(new Date(value));
  return `${year}-${pad(month)}-${pad(day)} ${pad(hour)}:${pad(minute)}`;
}

// 기기 시간대와 무관하게 계산한다. 한국은 서머타임이 없어 시차가 늘 9시간이다 (001 research R10)
export function toKst(date: Date) {
  const shifted = new Date(date.getTime() + KST_OFFSET_MS);
  return {
    year: shifted.getUTCFullYear(),
    month: shifted.getUTCMonth() + 1,
    day: shifted.getUTCDate(),
    weekday: shifted.getUTCDay(),
    hour: shifted.getUTCHours(),
    minute: shifted.getUTCMinutes(),
  };
}

function pad(value: number): string {
  return String(value).padStart(2, '0');
}
