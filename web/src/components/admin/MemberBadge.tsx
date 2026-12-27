import type { components } from '@gachibook/api-types';
import { STATUS_LABELS } from '@gachibook/shared';

import { MEMBER_TONES } from '@/components/display/memberStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';

/** 회원 상태 */
export const MemberBadge = ({ status }: Pick<components['schemas']['AdminMemberItem'], 'status'>) => (
  <StatusBadge tone={MEMBER_TONES[status]} label={STATUS_LABELS.member[status]} />
);
