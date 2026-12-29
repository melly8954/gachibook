'use client';

import { useInfiniteQuery } from '@tanstack/react-query';
import { BellOff } from 'lucide-react';
import { useState } from 'react';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { MemberOnly } from '@/components/member/MemberOnly';
import { BrowserPushButton } from '@/components/notification/BrowserPushButton';
import { NotificationDialog } from '@/components/notification/NotificationDialog';
import { NotificationRow } from '@/components/notification/NotificationRow';
import { ReadAllButton } from '@/components/notification/ReadAllButton';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useInbox, useReadNotification, useUnreadCount, type NotificationItem } from '@/lib/notification/notifications';

/** C-16 알림함 (009 FR-004) */
export default function Page() {
  return (
    <div className="mx-auto max-w-[760px]">
      <ScreenHeader title="알림함" />
      <MemberOnly>{() => <Notifications />}</MemberOnly>
    </div>
  );
}

function Notifications() {
  const { api } = useInbox();
  const { count } = useUnreadCount();
  const read = useReadNotification();
  const query = useInfiniteQuery({
    queryKey: [api],
    queryFn: ({ pageParam }) =>
      apiFetch<CursorPage<NotificationItem>>(`${api}?${new URLSearchParams(pageParam ? { cursor: pageParam } : {})}`),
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
  const lastId = query.data?.pages[0].items[0]?.id;
  return (
    <>
      <div className="empty:hidden md:mb-2">
        <BrowserPushButton>
          <p className="min-w-0 flex-1">화면을 닫아도 새 알림을 받을 수 있어요.</p>
        </BrowserPushButton>
      </div>
      <CursorList
        query={query}
        itemKey={({ id }) => id}
        listClass="border-t border-divider"
        header={() =>
          lastId !== undefined && (
            <div className="flex items-center justify-between gap-3">
              <p className="text-caption text-text-muted">안 읽은 알림 {count.toLocaleString('ko-KR')}개</p>
              <ReadAllButton lastId={lastId} />
            </div>
          )
        }
        renderItem={(item) => <NotificationRow notification={item} onOpen={() => open(item)} />}
        empty={
          <EmptyState
            icon={BellOff}
            message="아직 받은 알림이 없어요."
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
