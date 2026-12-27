'use client';

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { BellOff } from 'lucide-react';
import { Suspense } from 'react';

import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { BrowserPushButton } from '@/components/notification/BrowserPushButton';
import { NotificationRow } from '@/components/notification/NotificationRow';
import { ReadAllButton } from '@/components/notification/ReadAllButton';
import { apiFetch } from '@/lib/api/client';
import type { ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';
import { useInbox, useReadNotification, type NotificationItem } from '@/lib/notification/notifications';

const SPEC: ListSpec = { filters: [], sorts: [{ value: 'createdAt,desc', label: '최신순' }] };

/** H-11 알림함 (009 FR-004) */
export default function Page() {
  return (
    <Suspense>
      <Notifications />
    </Suspense>
  );
}

function Notifications() {
  const { api } = useInbox();
  const read = useReadNotification();
  const control = useListParams(SPEC);
  const { page, size } = control.params;
  const search = new URLSearchParams({ page: String(page), size: String(size) }).toString();
  const query = useQuery({
    queryKey: [api, search],
    queryFn: () => apiFetch<PagedResult<NotificationItem>>(`${api}?${search}`),
    placeholderData: keepPreviousData,
  });
  // 뒤쪽 페이지에서 눌러도 앞쪽의 안 읽은 알림까지 바뀌게, 가장 최근 알림은 첫 페이지에서 봄
  const newest = useQuery({
    queryKey: [api, 'newest'],
    queryFn: () => apiFetch<PagedResult<NotificationItem>>(`${api}?page=1&size=${size}`),
    enabled: page > 1,
  });
  const lastId = (page > 1 ? newest : query).data?.items[0]?.id;

  return (
    <>
      <PageHeader title="알림함" crumb="호스트 센터" actions={<ReadAllButton lastId={lastId} />} />
      <div className="mb-4 empty:hidden">
        <BrowserPushButton>
          <p>화면을 닫아도 새 알림을 받을 수 있어요.</p>
        </BrowserPushButton>
      </div>
      <PagedList
        caption="알림"
        control={control}
        query={query}
        filters={[]}
        renderItems={(items) => (
          <ul className="divide-y divide-divider">
            {items.map((item) => (
              <li key={item.id}>
                <NotificationRow notification={item} onOpen={() => void read(item.id)} />
              </li>
            ))}
          </ul>
        )}
        empty={<EmptyState icon={BellOff} message="아직 받은 알림이 없어요." />}
      />
      <p className="mt-3 text-admin-caption text-text-muted">90일이 지난 알림은 사라져요.</p>
    </>
  );
}
