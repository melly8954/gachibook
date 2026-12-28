import type { components } from '@gachibook/api-types';
import { STATUS_LABELS } from '@gachibook/shared';

import { BOOKING_TONES } from '@/components/display/bookingStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';

/** 예약 상태 이름표 */
export const BookingBadge = ({ status }: { status: components['schemas']['MyBookingItem']['status'] }) => (
  <StatusBadge tone={BOOKING_TONES[status]} label={STATUS_LABELS.guestBooking[status]} />
);

/** 삭제된 프로그램의 이름표 (006 FR-010) */
export const DeletedProgramBadge = () => <StatusBadge tone="gray" label={STATUS_LABELS.deletedProgram.DELETED} />;
