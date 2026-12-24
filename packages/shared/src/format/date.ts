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
