import { KST_OFFSET_MS } from './dateTime';

/** 손님 화면의 날짜 표기. 예: 2027년 1월 15일. 해를 넘겨 비교하는 일이 많아 연도를 늘 붙인다 (003 research R11) */
export function formatDate(value: string): string {
  // Date로 바꾸면 기기 시간대에 따라 하루가 밀릴 수 있어 글자로 나눔
  const [year, month, day] = value.split('-').map(Number);
  return `${year}년 ${month}월 ${day}일`;
}

/** 관리 화면의 날짜 표기. 예: 2027-01-15. API의 날짜 형식과 같다 (001 FR-005) */
export function formatAdminDate(value: string): string {
  return value;
}

const DAY_MS = 24 * 60 * 60 * 1000;

/** KST로 오늘부터 며칠 뒤의 날짜. API와 날짜 입력 칸의 형식(2027-01-15)이다 */
export function kstDateAfter(days: number, now: Date = new Date()): string {
  return new Date(now.getTime() + KST_OFFSET_MS + days * DAY_MS).toISOString().slice(0, 10);
}
