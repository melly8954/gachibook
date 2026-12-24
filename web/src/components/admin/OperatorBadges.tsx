import { STATUS_LABELS } from '@gachibook/shared';

import { StatusBadge } from '@/components/display/StatusBadge';

const { operator, operatorOtp } = STATUS_LABELS;

/** 운영자 계정의 활성 여부 */
export const ActiveBadge = ({ active }: { active: boolean }) =>
  active ? <StatusBadge tone="green" label={operator.ACTIVE} /> : <StatusBadge tone="gray" label={operator.INACTIVE} />;

/** 운영자 계정의 OTP 등록 여부 */
export const OtpBadge = ({ enrolled }: { enrolled: boolean }) =>
  enrolled ? (
    <StatusBadge tone="green" label={operatorOtp.OTP_ENROLLED} />
  ) : (
    <StatusBadge tone="yellow" label={operatorOtp.OTP_NOT_ENROLLED} />
  );
