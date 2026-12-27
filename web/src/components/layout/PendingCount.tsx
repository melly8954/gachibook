'use client';

import type { components } from '@gachibook/api-types';
import { useQuery } from '@tanstack/react-query';
import { usePathname } from 'next/navigation';
import { useEffect, useRef } from 'react';

import { apiFetch } from '@/lib/api/client';

type PendingCountProps = {
  api: string;
  /** 화면 낭독기가 숫자 앞에 읽는 이름. 예: 심사 대기 */
  label: string;
};

/** 메뉴 옆의 처리 대기 건수. 0이거나 읽지 못하면 보이지 않는다 (ui-design 6장) */
export function PendingCount({ api, label }: PendingCountProps) {
  const pathname = usePathname();
  const { data, refetch } = useQuery({
    queryKey: [api],
    queryFn: () => apiFetch<components['schemas']['PendingCount']>(api),
  });

  // 메뉴는 화면을 옮겨도 남아 있어 스스로 다시 읽지 않음 (005 research R11)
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
      <span className="sr-only"> {label} </span>
      {data.count.toLocaleString('ko-KR')}
      <span className="sr-only">건</span>
    </span>
  );
}
