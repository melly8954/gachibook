'use client';

import { CircleAlert } from 'lucide-react';

import { Button } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';

/** 화면의 한 영역만 불러오지 못했을 때 그 자리에 두는 안내 (001 FR-013). 화면 전체의 오류는 ErrorScreen이 맡는다 */
export function SectionError({ onRetry, loading }: { onRetry: () => void; loading: boolean }) {
  const { copy } = useArea();
  return (
    <div role="alert" className="flex flex-col items-center gap-3 rounded-control bg-surface px-4 py-6 text-center">
      <CircleAlert aria-hidden className="size-8 text-text-muted" />
      <p>{copy.temporaryTitle}</p>
      <Button onClick={onRetry} loading={loading}>
        다시 시도
      </Button>
    </div>
  );
}
