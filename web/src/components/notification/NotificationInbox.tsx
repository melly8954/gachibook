'use client';

import { useInfiniteQuery } from '@tanstack/react-query';
import { BellOff } from 'lucide-react';
import { useSearchParams } from 'next/navigation';
import { useState } from 'react';

import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { Tabs } from '@/components/list/Tabs';
import { apiFetch } from '@/lib/api/client';
import { useArea } from '@/lib/area/AreaProvider';
import { useInbox, useReadNotification, type NotificationItem } from '@/lib/notification/notifications';

import { NotificationDialog } from './NotificationDialog';
import { NotificationRow } from './NotificationRow';
import { ReadAllButton } from './ReadAllButton';

const TABS = { all: '전체', unread: '안 읽음' };
type Tab = keyof typeof TABS;

/** 손님 웹(C-16)과 호스트 센터(H-11)가 함께 쓰는 알림함의 내용 (009 FR-004). `emptyAction`은 알림이 없을 때의 버튼이다 */
export function NotificationInbox({ emptyAction }: { emptyAction?: React.ReactNode }) {
  const { api, path } = useInbox();
  const { isManage } = useArea();
  const tab: Tab = useSearchParams().get('tab') === 'unread' ? 'unread' : 'all';
  const read = useReadNotification();
  const query = useInfiniteQuery({
    queryKey: [api, tab],
    queryFn: ({ pageParam }) =>
      apiFetch<CursorPage<NotificationItem>>(
        `${api}?${new URLSearchParams({ unread: String(tab === 'unread'), ...(pageParam && { cursor: pageParam }) })}`,
      ),
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  const [opened, setOpened] = useState<NotificationItem | null>(null);
  const open = (item: NotificationItem) => {
    setOpened(item);
    if (!item.read) {
      void read(item.id);
    }
  };
  const change = (next: Tab) => {
    window.history.replaceState(null, '', next === 'all' ? path : `?tab=${next}`);
    window.scrollTo(0, 0);
  };
  const first = query.data?.pages[0];
  const lastId = first?.items[0]?.id;
  const captionClass = `text-text-muted ${isManage ? 'text-admin-caption' : 'text-caption'}`;
  return (
    <>
      <Tabs
        label="알림 구분"
        tabs={TABS}
        current={tab}
        onChange={change}
        action={
          lastId !== undefined && (
            <div className="flex items-center">
              <p className={captionClass}>{`${(first?.totalElements ?? 0).toLocaleString('ko-KR')}건 · 최신순`}</p>
              <ReadAllButton lastId={lastId} />
            </div>
          )
        }
      />
      <CursorList
        key={tab}
        query={query}
        itemKey={({ id }) => id}
        // 휴대폰 폭의 손님 웹은 상자 없이 구분선만 둠
        listClass={
          isManage
            ? 'divide-y divide-divider overflow-hidden rounded-admin-card border border-divider bg-card'
            : 'divide-y divide-divider max-md:border-b max-md:border-divider md:overflow-hidden md:rounded-card md:border md:border-divider'
        }
        renderItem={(item) => <NotificationRow notification={item} onOpen={() => open(item)} />}
        empty={
          <EmptyState
            icon={BellOff}
            message={tab === 'unread' ? '안 읽은 알림이 없어요.' : '아직 받은 알림이 없어요.'}
            action={emptyAction}
          />
        }
      />
      <NotificationDialog notification={opened} onClose={() => setOpened(null)} />
      {lastId !== undefined && !query.hasNextPage && (
        <p className={`py-4 text-center ${captionClass}`}>90일이 지난 알림은 사라져요.</p>
      )}
    </>
  );
}
