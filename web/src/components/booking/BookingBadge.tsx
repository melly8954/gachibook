import type { components } from '@gachibook/api-types';
import { STATUS_LABELS } from '@gachibook/shared';

import { BOOKING_TONES } from '@/components/display/bookingStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { TruncatedText } from '@/components/list/TruncatedText';

/** 예약 상태 이름표 */
export const BookingBadge = ({ status }: { status: components['schemas']['MyBookingItem']['status'] }) => (
  <StatusBadge tone={BOOKING_TONES[status]} label={STATUS_LABELS.booking[status]} />
);

/** 삭제된 프로그램의 이름표 (006 FR-010) */
export const DeletedProgramBadge = () => <StatusBadge tone="gray" label={STATUS_LABELS.deletedProgram.DELETED} />;

/** 표에 보일 예약한 프로그램의 제목 */
export const BookedProgramTitle = ({ title, deleted }: { title: string; deleted: boolean }) => (
  <span className="flex items-center gap-2">
    <TruncatedText text={title} />
    {deleted && <DeletedProgramBadge />}
  </span>
);
