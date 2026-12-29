'use client';

import { formatAdminDateTime, formatDateTime } from '@gachibook/shared';
import { ChevronRight } from 'lucide-react';

import { useArea } from '@/lib/area/AreaProvider';
import type { NotificationItem } from '@/lib/notification/notifications';

type NotificationRowProps = {
  notification: NotificationItem;
  onOpen: () => void;
};

/** 알림함의 한 줄. 누르면 내용 창을 연다 (ui-design 8장, 009 screens 2장) */
export function NotificationRow({ notification, onOpen }: NotificationRowProps) {
  const { isManage } = useArea();
  return (
    <button
      type="button"
      aria-haspopup="dialog"
      onClick={onOpen}
      className={`flex w-full gap-2.5 py-3 text-left hover:bg-surface ${isManage ? 'px-5' : 'md:px-5'}`}
    >
      <RowContent notification={notification} />
      <ChevronRight aria-hidden className="size-5 shrink-0 self-center text-text-muted" />
    </button>
  );
}

function RowContent({ notification: { message, detail, read, createdAt } }: { notification: NotificationItem }) {
  const { isManage } = useArea();
  return (
    <>
      {/* 읽은 알림도 점의 자리를 비워 글의 왼쪽을 맞춤 */}
      <span aria-hidden className={`mt-2 size-2 shrink-0 rounded-pill ${read ? '' : 'bg-primary-fill'}`} />
      <span className="flex min-w-0 flex-1 flex-col gap-1 wrap-anywhere">
        <span className={read ? '' : 'font-bold'}>
          {!read && <span className="sr-only">안 읽음 </span>}
          {message}
        </span>
        {detail && (
          <span className="truncate text-text-muted">{detail}</span>
        )}
        <span className={`text-text-muted tabular-nums ${isManage ? 'text-admin-caption' : 'text-caption'}`}>
          {isManage ? formatAdminDateTime(createdAt) : formatDateTime(createdAt)}
        </span>
      </span>
    </>
  );
}
