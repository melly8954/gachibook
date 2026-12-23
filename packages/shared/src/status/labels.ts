/**
 * 상태 이름표. 모든 영역이 같은 이름을 쓰게 여기에만 둔다 (001 FR-014)
 *
 * 상태 값은 그 상태를 만드는 spec이 채운다. 상태 전이 같은 업무 규칙은 서버에만 둔다.
 */
export const STATUS_LABELS = {
  // TODO: 입점 상태 이름 (specs/005-host-onboarding)
  host: {},
  // TODO: 프로그램 상태 이름 (specs/006-program-schedule)
  program: {},
  // TODO: 예약 상태 이름 (specs/008-booking)
  booking: {},
} as const satisfies Record<string, Record<string, string>>;
