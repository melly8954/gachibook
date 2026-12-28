'use client';

import type { components } from '@gachibook/api-types';
import { STATUS_LABELS } from '@gachibook/shared';

import { BOOKING_TONES } from '@/components/display/bookingStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { TruncatedText } from '@/components/list/TruncatedText';
import { useArea } from '@/lib/area/AreaProvider';

type BookingStatus = components['schemas']['MyBookingItem']['status'];

/** 예약 상태 이름표. 손님 화면과 관리 화면의 이름이 다르다 (008 FR-007) */
export function BookingBadge({ status }: { status: BookingStatus }) {
  const labels = useArea().isManage ? STATUS_LABELS.booking : STATUS_LABELS.guestBooking;
  return <StatusBadge tone={BOOKING_TONES[status]} label={labels[status]} />;
}

/** 삭제된 프로그램의 이름표 (006 FR-010) */
export const DeletedProgramBadge = () => <StatusBadge tone="gray" label={STATUS_LABELS.deletedProgram.DELETED} />;

/** 표에 보일 예약한 프로그램의 제목 */
export const BookedProgramTitle = ({ title, deleted }: { title: string; deleted: boolean }) => (
  <span className="flex items-center gap-2">
    <TruncatedText text={title} />
    {deleted && <DeletedProgramBadge />}
  </span>
);
