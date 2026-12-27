import type { components } from '@gachibook/api-types';
import { BOOKING_REASON_LABELS } from '@gachibook/shared';

const LABELS: Record<string, string> = { ...BOOKING_REASON_LABELS.guest, ...BOOKING_REASON_LABELS.system };

/** 거절되거나 취소된 사유. 고른 이름과 적은 글을 줄을 나누어 보인다 */
export function BookingReason({ reason: { code, text } }: { reason: components['schemas']['BookingReasonView'] }) {
  return (
    <>
      {code && <span>{LABELS[code]}</span>}
      {text && <span className="wrap-anywhere whitespace-pre-line">{text}</span>}
    </>
  );
}
