/**
 * 상태 이름표. 모든 영역이 같은 이름을 쓰게 여기에만 둔다 (001 FR-014)
 *
 * 상태 값은 그 상태를 만드는 spec이 채운다. 상태 전이 같은 업무 규칙은 서버에만 둔다.
 */
export const STATUS_LABELS = {
  hostReview: { PENDING: '심사 중', APPROVED: '승인', REJECTED: '반려' },
  host: { ACTIVE: '활동 중', SUSPENDED: '활동 정지', RESIGNED: '그만둠' },
  // 손님의 프로그램 카드에 다는 임박·마감 표시 (007 "프로그램 카드")
  scheduleBadge: {
    SEATS_LOW: '정원 마감 임박',
    DEADLINE_SOON: '일정 마감 임박',
    SOLD_OUT: '정원 마감',
    CLOSED: '예약 마감',
  },
  program: { DRAFT: '작성 중', PUBLIC: '공개', PRIVATE: '비공개', OPERATOR_HIDDEN: '운영자 비공개' },
  // 예약 마감은 API의 상태 값이 아니라 예정 일정의 bookingClosed로 정함 (006 research R5)
  schedule: { UPCOMING: '예정', BOOKING_CLOSED: '예약 마감', ENDED: '종료', CANCELLED: '취소' },
  // API의 상태 값이 아니라 삭제 여부로 정함. 호스트의 상태 조건에 나오지 않게 program과 나눔 (006 FR-010)
  deletedProgram: { DELETED: '삭제됨' },
  booking: {
    REQUESTED: '신청됨',
    CONFIRMED: '확정됨',
    REJECTED: '거절됨',
    CANCELLED_BY_GUEST: '손님 취소',
    CANCELLED_BY_HOST: '호스트 취소',
    COMPLETED: '완료',
    NO_SHOW: '노쇼',
  },
  // 개인정보를 지운 회원은 목록에 없으므로 이름을 두지 않음 (011 research R5)
  member: { ACTIVE: '활성', WITHDRAWING: '탈퇴 유예' },
  // 예약 이력에서 상태나 인원을 바꾼 주체 (008 FR-007)
  bookingActor: { GUEST: '손님', HOST: '호스트', SYSTEM: '시스템' },
  // 저장된 상태가 아니라 보는 시각으로 정한 상태 (010 FR-003)
  notice: { DRAFT: '작성 중', SCHEDULED: '게시 예약', PUBLISHED: '게시', HIDDEN: '숨김' },
  // 배너의 노출 상태 (010 research R1)
  banner: { LIVE: '노출 중', UPCOMING: '예정', ENDED: '종료', TARGET_HIDDEN: '연결 대상이 안 보여 숨김' },
  // 추천 줄이 홈에 보이는지와 안 보이는 이유 (010 research R7)
  recommendation: {
    LIVE: '노출 중',
    UPCOMING: '예정',
    ENDED: '종료',
    DELETED: '삭제된 프로그램',
    OPERATOR_HIDDEN: '운영자 비공개',
    PRIVATE: '비공개',
    CATEGORY_HIDDEN: '숨긴 카테고리',
    NO_SCHEDULE: '예약 가능한 일정 없음',
    OVER_LIMIT: '앞에 6개가 있어 안 보임',
  },
  operator: { ACTIVE: '활성', INACTIVE: '비활성' },
  operatorOtp: { OTP_ENROLLED: '등록됨', OTP_NOT_ENROLLED: '미등록' },
} as const satisfies Record<string, Record<string, string>>;

/** 예약이 취소되거나 거절된 사유의 이름. 손님이 고르는 값은 `guest`다 (008 FR-005, FR-006) */
export const BOOKING_REASON_LABELS = {
  guest: { SCHEDULE_CHANGE: '일정 변경', PERSONAL: '개인 사정', OTHER_PROGRAM: '다른 프로그램 예약', OTHER: '기타' },
  system: { EXPIRED: '기한 안에 확정되지 않음' },
} as const satisfies Record<string, Record<string, string>>;

/** 프로그램의 유형, 난이도, 확정 방식 이름 (006 FR-001~FR-003) */
export const PROGRAM_LABELS = {
  type: { SINGLE: '단회형', COURSE: '과정형' },
  level: { INTRO: '입문', BEGINNER: '초급', INTERMEDIATE: '중급', ADVANCED: '고급' },
  confirmMode: { AUTO: '자동 확정', APPROVAL: '호스트 승인' },
} as const satisfies Record<string, Record<string, string>>;

/** 배너가 연결하는 대상의 종류 이름 (010 FR-001) */
export const BANNER_LINK_LABELS = {
  NONE: '없음',
  PROGRAM: '프로그램',
  CATEGORY: '카테고리',
  NOTICE: '공지',
} as const satisfies Record<string, string>;

/** 공지의 대상 이름 (010 FR-003) */
export const NOTICE_AUDIENCE_LABELS = { ALL: '전체', HOST: '호스트 대상' } as const satisfies Record<string, string>;
