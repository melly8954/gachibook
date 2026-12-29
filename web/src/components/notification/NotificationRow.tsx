'use client';

import { formatAdminDateTime, formatDateTime } from '@gachibook/shared';
import { ChevronRight } from 'lucide-react';
import Link from 'next/link';

import { useArea } from '@/lib/area/AreaProvider';
import type { NotificationItem } from '@/lib/notification/notifications';

type NotificationRowProps = {
  notification: NotificationItem;
  /** 손님은 누를 때마다, 호스트는 안 읽은 알림을 누를 때 부른다 */
  onOpen: () => void;
};

/**
 * 알림함의 한 줄 (ui-design 8장, 009 screens 2장)
 *
 * 손님은 내용 창을 열고, 호스트는 응답을 기다리지 않고 바로 연결 대상으로 간다.
 */
export function NotificationRow({ notification, onOpen }: NotificationRowProps) {
  const { isManage } = useArea();
  if (isManage) {
    return (
      <Link
        href={notification.targetPath}
        onClick={notification.read ? undefined : onOpen}
        className="flex gap-2.5 px-5 py-3 hover:bg-surface"
      >
        <RowContent notification={notification} />
      </Link>
    );
  }
  return (
    <button
      type="button"
      aria-haspopup="dialog"
      onClick={onOpen}
      className="flex w-full gap-2.5 border-b border-divider py-3 text-left"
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
          <span className={`text-text-muted ${isManage ? 'line-clamp-2 whitespace-pre-line' : 'truncate'}`}>
            {detail}
          </span>
        )}
        <span className={`text-text-muted tabular-nums ${isManage ? 'text-admin-caption' : 'text-caption'}`}>
          {isManage ? formatAdminDateTime(createdAt) : formatDateTime(createdAt)}
        </span>
      </span>
    </>
  );
}
