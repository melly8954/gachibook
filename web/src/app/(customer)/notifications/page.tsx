'use client';

import { useInfiniteQuery } from '@tanstack/react-query';
import { BellOff } from 'lucide-react';
import { useSearchParams } from 'next/navigation';
import { Suspense, useState } from 'react';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { Tabs } from '@/components/list/Tabs';
import { MemberOnly } from '@/components/member/MemberOnly';
import { BrowserPushButton } from '@/components/notification/BrowserPushButton';
import { NotificationDialog } from '@/components/notification/NotificationDialog';
import { NotificationRow } from '@/components/notification/NotificationRow';
import { ReadAllButton } from '@/components/notification/ReadAllButton';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useInbox, useReadNotification, type NotificationItem } from '@/lib/notification/notifications';

const TABS = { all: '전체', unread: '안 읽음' };
type Tab = keyof typeof TABS;

/** C-16 알림함 (009 FR-004) */
export default function Page() {
  return (
    <div className="mx-auto max-w-[760px]">
      <ScreenHeader title="알림함" />
      <MemberOnly>
        {() => (
          <Suspense>
            <Notifications />
          </Suspense>
        )}
      </MemberOnly>
    </div>
  );
}

function Notifications() {
  const { api, path } = useInbox();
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
  return (
    <>
      <div className="empty:hidden md:mb-2">
        <BrowserPushButton>
          <p className="min-w-0 flex-1">화면을 닫아도 새 알림을 받을 수 있어요.</p>
        </BrowserPushButton>
      </div>
      <Tabs
        label="알림 구분"
        tabs={TABS}
        current={tab}
        onChange={change}
        action={
          lastId !== undefined && (
            <div className="flex items-center">
              <p className="text-caption text-text-muted">{`${(first?.totalElements ?? 0).toLocaleString('ko-KR')}건 · 최신순`}</p>
              <ReadAllButton lastId={lastId} />
            </div>
          )
        }
      />
      <CursorList
        key={tab}
        query={query}
        itemKey={({ id }) => id}
        listClass=""
        renderItem={(item) => <NotificationRow notification={item} onOpen={() => open(item)} />}
        empty={
          <EmptyState
            icon={BellOff}
            message={tab === 'unread' ? '안 읽은 알림이 없어요.' : '아직 받은 알림이 없어요.'}
            action={<ButtonLink href="/programs">프로그램 둘러보기</ButtonLink>}
          />
        }
      />
      <NotificationDialog notification={opened} onClose={() => setOpened(null)} />
      {lastId !== undefined && !query.hasNextPage && (
        <p className="py-4 text-center text-caption text-text-muted">90일이 지난 알림은 사라져요.</p>
      )}
    </>
  );
}
