import type { components } from '@gachibook/api-types';
import { formatAdminDateTime } from '@gachibook/shared';

/** 호스트가 받은 예약 API (008 contracts/booking-api.md 2장) */
export const HOST_BOOKINGS_API = '/api/host/bookings';

/** 처리 대기 건수. 예약을 처리한 화면은 이 키의 데이터를 다시 읽게 한다 */
export const PENDING_BOOKINGS_API = `${HOST_BOOKINGS_API}/pending-count`;

/** H-07 예약 목록 (008 contracts/screens.md 1장) */
export const HOST_BOOKINGS_PATH = '/host/bookings';

/** H-08 예약 상세 */
export const hostBookingPath = (id: number) => `${HOST_BOOKINGS_PATH}/${id}`;

/** 그 일정의 예약을 상태와 관계없이 보이는 H-07 (006 H-05) */
export const scheduleBookingsPath = (programId: number, scheduleId: number) =>
  `${HOST_BOOKINGS_PATH}?${new URLSearchParams({
    programId: String(programId),
    scheduleId: String(scheduleId),
    status: 'ALL',
  }).toString()}`;

/** 그 프로그램의 처리를 기다리는 신청을 보이는 H-07 (006 H-03) */
export const pendingBookingsPath = (programId: number) =>
  `${HOST_BOOKINGS_PATH}?${new URLSearchParams({ programId: String(programId), status: 'REQUESTED' }).toString()}`;

/** 탈퇴해 개인정보가 지워진 예약자의 이름 (008 contracts/screens.md 2장) */
export const guestLabel = (name: string | null) => name ?? '탈퇴한 회원';

/** 예약 목록의 기간 조건이 견주는 시각 (008 H-07, 011 A-12) */
export const DATE_BASIS_LABELS = { FIRST_SESSION: '첫 회차 일시', REQUESTED: '신청 시각' };

/** 목록에 보일 일정. 예: 2027-01-13 19:00 외 3회 */
export const scheduleLabel = ({
  firstSessionStartAt,
  sessionCount,
}: Pick<components['schemas']['HostBookingItem'], 'firstSessionStartAt' | 'sessionCount'>) =>
  formatAdminDateTime(firstSessionStartAt) + (sessionCount > 1 ? ` 외 ${sessionCount - 1}회` : '');
