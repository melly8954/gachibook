/** 손님의 예약 API */
export const BOOKINGS_API = '/api/bookings';

/** C-05 내 예약 목록 (008 contracts/screens.md 1장) */
export const BOOKINGS_PATH = '/bookings';

/** C-06 내 예약 상세 */
export const bookingPath = (id: number) => `${BOOKINGS_PATH}/${id}`;

/** C-04 예약 신청 */
export const bookPath = (programId: number | string, scheduleId: number | string, people?: number) =>
  `/programs/${programId}/book?scheduleId=${scheduleId}${people ? `&people=${people}` : ''}`;
