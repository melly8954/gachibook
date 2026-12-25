'use client';

import type { components } from '@gachibook/api-types';
import { useQuery } from '@tanstack/react-query';
import { usePathname } from 'next/navigation';
import { useEffect, useRef } from 'react';

import { apiFetch } from '@/lib/api/client';

/** 심사를 처리한 화면은 이 키의 데이터를 다시 읽게 한다 */
export const PENDING_COUNT_API = '/api/admin/host-reviews/pending-count';

/** "입점 신청" 메뉴 옆의 심사 대기 건수. 0이거나 읽지 못하면 보이지 않는다 (005 FR-002, ui-design 6장) */
export function HostReviewCount() {
  const pathname = usePathname();
  const { data, refetch } = useQuery({
    queryKey: [PENDING_COUNT_API],
    queryFn: () => apiFetch<components['schemas']['PendingCount']>(PENDING_COUNT_API),
  });

  // 메뉴는 화면을 옮겨도 남아 있어 스스로 다시 읽지 않음 (research R11)
  const readAt = useRef(pathname);
  useEffect(() => {
    if (readAt.current !== pathname) {
      readAt.current = pathname;
      void refetch();
    }
  }, [pathname, refetch]);

  if (!data?.count) {
    return null;
  }
  return (
    <span className="ml-auto pl-2 font-bold text-primary tabular-nums">
      <span className="sr-only"> 심사 대기 </span>
      {data.count.toLocaleString('ko-KR')}
      <span className="sr-only">건</span>
    </span>
  );
}
