import type { components } from '@gachibook/api-types';

export type ProgramDetail = components['schemas']['ProgramDetail'];
export type ScheduleDetail = components['schemas']['ScheduleDetail'];

/** API와 화면의 주소 (006 program-api 1·2장, screens 1장) */
export const PROGRAMS_API = '/api/host/programs';
export const PROGRAMS_PATH = '/host/programs';

const at = (base: string, id: number | string) => `${base}/${encodeURIComponent(id)}`;

export const programApi = (id: number | string) => at(PROGRAMS_API, id);
export const programPath = (id: number | string) => at(PROGRAMS_PATH, id);
export const schedulesApi = (programId: number | string) => `${programApi(programId)}/schedules`;
export const schedulesPath = (programId: number | string) => `${programPath(programId)}/schedules`;

/** 공개한 프로그램이 손님에게 보이는지 (006 program-api 1장) */
export const GUEST_VISIBILITY_LABELS = {
  VISIBLE: '손님에게 보임',
  CATEGORY_HIDDEN: '카테고리 숨김',
  NO_UPCOMING_SCHEDULE: '예약 가능한 일정 없음',
} as const satisfies Record<NonNullable<ProgramDetail['guestVisibility']>, string>;

/** 예정 일정은 마감 시각이 지났으면 "예약 마감"으로 보인다 (006 H-05) */
export const scheduleStatus = ({ status, bookingClosed }: ScheduleDetail) =>
  status === 'UPCOMING' && bookingClosed ? 'BOOKING_CLOSED' : status;
