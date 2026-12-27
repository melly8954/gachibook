'use client';

import { formatUnreadCount } from '@gachibook/shared';
import { Bell } from 'lucide-react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';

import { useArea } from '@/lib/area/AreaProvider';
import { useInbox, useUnreadCount } from '@/lib/notification/notifications';

/** 알림함으로 가는 아이콘과 안 읽은 수 (ui-design 6·8장). 로그인하지 않았으면 숫자 없이 보인다 */
export function NotificationBell() {
  const { isManage } = useArea();
  const { path } = useInbox();
  const unread = formatUnreadCount(useUnreadCount().count);
  return (
    <Link
      href={path}
      aria-label={unread ? `알림함, 안 읽은 알림 ${unread}개` : '알림함'}
      aria-current={usePathname() === path ? 'page' : undefined}
      className={`relative flex shrink-0 items-center justify-center aria-[current]:text-primary ${isManage ? 'size-9' : 'size-12'}`}
    >
      <Bell aria-hidden className={isManage ? 'size-5' : 'size-6'} />
      {unread && (
        <span
          aria-hidden
          className={`absolute left-1/2 flex h-4.5 min-w-4.5 items-center justify-center rounded-pill bg-primary px-1 text-[11px] leading-none font-bold text-on-primary tabular-nums ${isManage ? 'top-0' : 'top-1.5'}`}
        >
          {unread}
        </span>
      )}
    </Link>
  );
}

/** "알림함" 메뉴 옆의 안 읽은 수 (009 H-11) */
export function UnreadMenuCount() {
  const unread = formatUnreadCount(useUnreadCount().count);
  return (
    unread && (
      <span className="ml-auto pl-2 font-bold text-primary tabular-nums">
        <span className="sr-only"> 안 읽은 알림 </span>
        {unread}
        <span className="sr-only">개</span>
      </span>
    )
  );
}
