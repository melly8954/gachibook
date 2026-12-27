/** 예약 상태의 색 (ui-design 2장 "예약 상태 색") */
export const BOOKING_TONES = {
  REQUESTED: 'yellow',
  CONFIRMED: 'green',
  REJECTED: 'gray',
  CANCELLED_BY_GUEST: 'gray',
  CANCELLED_BY_HOST: 'gray',
  COMPLETED: 'blue',
  NO_SHOW: 'gray',
} as const;
