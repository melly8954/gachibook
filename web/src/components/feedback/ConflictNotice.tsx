'use client';

import { errorKind, type ApiClientError } from '@gachibook/shared';
import { TriangleAlert } from 'lucide-react';

import { Button } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';

export const isConflict = (error: unknown): error is ApiClientError =>
  ['conflictModified', 'alreadyProcessed'].includes(errorKind(error));

type ConflictNoticeProps = {
  error: ApiClientError;
  /** 이미 처리된 건의 현재 상태 값을 화면 이름으로 바꾼다 */
  statusLabel?: (status: string) => string;
  /** 먼저 수정된 때의 안내. 화면에 입력한 내용이 없으면 바꾼다 */
  modified?: { title: string; body: string };
  loading?: boolean;
  onReload: () => void;
};

/** 다른 사용자가 먼저 수정했거나 처리했을 때의 안내와 다시 불러오기 (001 FR-022) */
export function ConflictNotice({ error, statusLabel, modified, loading, onReload }: ConflictNoticeProps) {
  const { copy } = useArea();
  const processed = errorKind(error) === 'alreadyProcessed';
  const status = processed ? currentStatus(error) : null;
  return (
    <div
      role="alert"
      className="flex flex-wrap items-center gap-3 rounded-control bg-badge-yellow px-4 py-3 text-badge-yellow-text"
    >
      <TriangleAlert aria-hidden className="size-5 shrink-0" />
      <div className="min-w-60 flex-1">
        <p className="font-bold">{processed ? copy.processedTitle : (modified?.title ?? copy.modifiedTitle)}</p>
        {!processed && <p>{modified?.body ?? copy.modifiedBody}</p>}
        {status && statusLabel && <p>현재 상태: {statusLabel(status)}</p>}
      </div>
      <Button onClick={onReload} loading={loading}>
        최신 내용 불러오기
      </Button>
    </div>
  );
}

/** 이미 처리된 건의 현재 상태 값 */
export function currentStatus({ details }: ApiClientError): string | null {
  const status = (details as { currentStatus?: unknown } | null)?.currentStatus;
  return typeof status === 'string' ? status : null;
}
