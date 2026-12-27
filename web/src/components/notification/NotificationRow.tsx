'use client';

import { formatAdminDateTime, formatDateTime } from '@gachibook/shared';
import Link from 'next/link';

import { useArea } from '@/lib/area/AreaProvider';
import type { NotificationItem } from '@/lib/notification/notifications';

type NotificationRowProps = {
  notification: NotificationItem;
  onOpen: () => void;
};

/** 알림함의 한 줄. 누르면 응답을 기다리지 않고 바로 연결 대상으로 간다 (ui-design 8장, 009 screens 2장) */
export function NotificationRow({ notification, onOpen }: NotificationRowProps) {
  const { isManage } = useArea();
  const { message, detail, targetPath, read, createdAt } = notification;
  return (
    <Link
      href={targetPath}
      onClick={read ? undefined : onOpen}
      className={`flex gap-2.5 ${isManage ? 'px-5 py-3 hover:bg-surface' : 'border-b border-divider py-3'}`}
    >
      {/* 읽은 알림도 점의 자리를 비워 글의 왼쪽을 맞춤 */}
      <span aria-hidden className={`mt-2 size-2 shrink-0 rounded-pill ${read ? '' : 'bg-primary-fill'}`} />
      <span className="flex min-w-0 flex-1 flex-col gap-1 wrap-anywhere">
        <span className={read ? '' : 'font-bold'}>
          {!read && <span className="sr-only">안 읽음 </span>}
          {message}
        </span>
        {detail && <span className="line-clamp-2 whitespace-pre-line text-text-muted">{detail}</span>}
        <span className={`text-text-muted tabular-nums ${isManage ? 'text-admin-caption' : 'text-caption'}`}>
          {isManage ? formatAdminDateTime(createdAt) : formatDateTime(createdAt)}
        </span>
      </span>
    </Link>
  );
}
