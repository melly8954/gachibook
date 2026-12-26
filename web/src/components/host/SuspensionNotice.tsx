import { formatDateTime } from '@gachibook/shared';
import { TriangleAlert } from 'lucide-react';

import type { MyHost } from '@/lib/host/session';

/** 활동 정지 안내. 호스트 센터의 모든 화면에서 제목 앞에 보인다 (005 FR-003, ui-design 6장) */
export function SuspensionNotice({ suspension }: { suspension: NonNullable<MyHost['suspension']> }) {
  return (
    <div
      role="status"
      className="mb-5 flex items-start gap-3 rounded-admin-card bg-badge-yellow px-4 py-3 text-badge-yellow-text"
    >
      <TriangleAlert aria-hidden className="size-5 shrink-0" />
      <div className="min-w-0 flex-1">
        <p className="font-bold">활동이 정지됐어요. ({formatDateTime(suspension.suspendedAt)})</p>
        <p className="wrap-anywhere whitespace-pre-line">사유: {suspension.reason}</p>
        <p>정지 중에도 기존 예약을 처리하고 일정을 취소할 수 있어요.</p>
      </div>
    </div>
  );
}
