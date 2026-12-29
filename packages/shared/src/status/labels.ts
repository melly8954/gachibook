/**
 * 상태 이름표. 화면마다 따로 적지 않게 여기에만 둔다 (001 FR-014)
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
  // 호스트 센터와 관리자 콘솔의 예약 상태. 손님에게는 guestBooking을 보임 (008 FR-007)
  booking: {
    REQUESTED: '확정 대기',
    CONFIRMED: '예약 확정',
    REJECTED: '예약 거절',
    CANCELLED_BY_GUEST: '손님 취소',
    CANCELLED_BY_HOST: '호스트 취소',
    COMPLETED: '참여 완료',
    NO_SHOW: '노쇼',
  },
  // "손님 취소"처럼 호스트가 부르는 말은 손님에게 어색하므로 손님이 읽는 말로 따로 둠 (008 FR-007)
  guestBooking: {
    REQUESTED: '확정을 기다려요',
    CONFIRMED: '예약됐어요',
    REJECTED: '거절됐어요',
    CANCELLED_BY_GUEST: '내가 취소했어요',
    CANCELLED_BY_HOST: '호스트가 취소했어요',
    COMPLETED: '다녀왔어요',
    NO_SHOW: '참여하지 않았어요',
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

/** 작업 기록의 작업 종류 이름 (012 data-model 1장) */
export const AUDIT_ACTION_LABELS = {
  HOST_APPLICATION_APPROVED: '입점 승인',
  HOST_APPLICATION_REJECTED: '입점 반려',
  HOST_NAME_CHANGE_APPROVED: '활동명 변경 승인',
  HOST_NAME_CHANGE_REJECTED: '활동명 변경 반려',
  HOST_SUSPENDED: '호스트 활동 정지',
  HOST_RELEASED: '호스트 정지 해제',
  PROGRAM_HIDDEN: '프로그램 비공개',
  PROGRAM_HIDING_RELEASED: '프로그램 비공개 해제',
  CATEGORY_CREATED: '카테고리 등록',
  CATEGORY_UPDATED: '카테고리 수정',
  CATEGORY_REORDERED: '카테고리 순서 변경',
  CATEGORY_DELETED: '카테고리 삭제',
  TERMS_CREATED: '약관 등록',
  TERMS_UPDATED: '약관 수정',
  TERMS_DELETED: '약관 삭제',
  PRICE_RANGE_CREATED: '가격 구간 등록',
  PRICE_RANGE_UPDATED: '가격 구간 수정',
  PRICE_RANGE_REORDERED: '가격 구간 순서 변경',
  PRICE_RANGE_DELETED: '가격 구간 삭제',
  BANNER_CREATED: '배너 등록',
  BANNER_UPDATED: '배너 수정',
  BANNER_DELETED: '배너 삭제',
  RECOMMENDATION_CREATED: '추천 등록',
  RECOMMENDATION_UPDATED: '추천 수정',
  RECOMMENDATION_REORDERED: '추천 순서 변경',
  RECOMMENDATION_DELETED: '추천 삭제',
  NOTICE_CREATED: '공지 등록',
  NOTICE_UPDATED: '공지 수정',
  NOTICE_HIDDEN: '공지 숨김',
  NOTICE_SHOWN: '공지 다시 보이기',
  NOTICE_DELETED: '공지 삭제',
  OPERATOR_CREATED: '운영자 계정 생성',
  OPERATOR_UPDATED: '운영자 계정 수정',
  OPERATOR_DEACTIVATED: '운영자 계정 비활성화',
  OPERATOR_ACTIVATED: '운영자 계정 재활성화',
  OPERATOR_PASSWORD_RESET: '운영자 비밀번호 초기화',
  OPERATOR_OTP_RESET: '운영자 OTP 초기화',
  AUDIT_CHECKED: '운영 기록 점검 완료',
} as const satisfies Record<string, string>;

/** 접근 기록이 남는 화면의 이름. 호스트의 화면은 관리자 콘솔의 같은 이름과 구분한다 (docs/ui/screens.md) */
export const AUDIT_SCREEN_LABELS = {
  'A-05': '입점 신청 상세',
  'A-06': '호스트 목록',
  'A-07': '호스트 상세',
  'A-08': '회원 목록',
  'A-09': '회원 상세',
  'A-12': '예약 목록',
  'A-13': '예약 상세',
  'A-26': '운영 기록',
  'H-07': '호스트 센터 예약 목록',
  'H-08': '호스트 센터 예약 상세',
} as const satisfies Record<string, string>;

/** 접근 기록의 종류 이름 (012 data-model 2장) */
export const ACCESS_KIND_LABELS = {
  DETAIL: '상세 조회',
  LIST: '목록 조회',
  SEARCH: '검색',
  EXPORT: '내려받기',
  LOGIN_SUCCESS: '로그인 성공',
  LOGIN_FAILURE: '로그인 실패',
} as const satisfies Record<string, string>;
