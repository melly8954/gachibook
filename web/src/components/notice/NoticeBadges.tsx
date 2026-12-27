import { NOTICE_AUDIENCE_LABELS } from '@gachibook/shared';

import { StatusBadge } from '@/components/display/StatusBadge';

/** 상단 고정 표시 (ui-design 2장 "공지 상태 색") */
export const PinnedBadge = () => <StatusBadge tone="yellow" label="고정" />;

/** 호스트 대상 표시 (010 H-10) */
export const HostAudienceBadge = () => <StatusBadge tone="gray" label={NOTICE_AUDIENCE_LABELS.HOST} />;
