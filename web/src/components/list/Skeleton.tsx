'use client';

import { useArea } from '@/lib/area/AreaProvider';

/** 처음 불러오는 동안의 자리 표시. 손님 화면은 카드, 관리 화면은 표의 행 모양이다 (ui-design 8장) */
export function Skeleton({ count = 4 }: { count?: number }) {
  const { isManage } = useArea();
  const items = Array.from({ length: count }, (_, index) => index);
  return (
    <div aria-busy="true" className={isManage ? 'flex flex-col gap-2' : 'grid gap-4 md:grid-cols-2 md:gap-6'}>
      <span className="sr-only">불러오는 중</span>
      {items.map((item) => (
        <div
          key={item}
          aria-hidden
          className={`animate-pulse ${isManage ? 'h-11 rounded-admin-control bg-divider/60' : 'h-28 rounded-card bg-surface'}`}
        />
      ))}
    </div>
  );
}
