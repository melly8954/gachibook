import { TERMS_STATUS_LABELS } from '@gachibook/shared';

import { StatusBadge } from '@/components/display/StatusBadge';

import type { AdminTerms } from './adminTerms';

const TONES = { UPCOMING: 'yellow', CURRENT: 'green', PREVIOUS: 'gray' } as const;

export function TermsStatusBadge({ status }: Pick<AdminTerms, 'status'>) {
  return <StatusBadge tone={TONES[status]} label={TERMS_STATUS_LABELS[status]} />;
}
