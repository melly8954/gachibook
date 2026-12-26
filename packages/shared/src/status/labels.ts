/**
 * 상태 이름표. 모든 영역이 같은 이름을 쓰게 여기에만 둔다 (001 FR-014)
 *
 * 상태 값은 그 상태를 만드는 spec이 채운다. 상태 전이 같은 업무 규칙은 서버에만 둔다.
 */
export const STATUS_LABELS = {
  hostReview: { PENDING: '심사 중', APPROVED: '승인', REJECTED: '반려' },
  host: { ACTIVE: '활동 중', SUSPENDED: '활동 정지', RESIGNED: '그만둠' },
  // TODO: 프로그램 상태 이름 (specs/006-program-schedule)
  program: {},
  // 손님의 프로그램 카드에 다는 임박·마감 표시 (007 "프로그램 카드")
  scheduleBadge: {
    SEATS_LOW: '정원 마감 임박',
    DEADLINE_SOON: '일정 마감 임박',
    SOLD_OUT: '정원 마감',
    CLOSED: '예약 마감',
  },
  // TODO: 예약 상태 이름 (specs/008-booking)
  booking: {},
  operator: { ACTIVE: '활성', INACTIVE: '비활성' },
  operatorOtp: { OTP_ENROLLED: '등록됨', OTP_NOT_ENROLLED: '미등록' },
} as const satisfies Record<string, Record<string, string>>;
