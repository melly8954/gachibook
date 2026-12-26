/** 프로그램 상태의 색 (ui-design 2장 "프로그램과 일정 상태 색") */
export const PROGRAM_TONES = { DRAFT: 'gray', PUBLIC: 'green', PRIVATE: 'gray', OPERATOR_HIDDEN: 'yellow' } as const;

/** 일정 상태의 색 (ui-design 2장 "프로그램과 일정 상태 색") */
export const SCHEDULE_TONES = { UPCOMING: 'green', BOOKING_CLOSED: 'yellow', ENDED: 'gray', CANCELLED: 'gray' } as const;
