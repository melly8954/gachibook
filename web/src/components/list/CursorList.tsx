'use client';

import type { InfiniteData, UseInfiniteQueryResult } from '@tanstack/react-query';
import { LoaderCircle } from 'lucide-react';
import { useEffect, useRef } from 'react';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { Button } from '@/components/ui/Button';
import { useScrollRestore } from '@/lib/list/useScrollRestore';

import { Skeleton } from './Skeleton';

export type CursorPage<T> = { items: T[]; nextCursor: string | null; totalElements: number | null };

type CursorListProps<T> = {
  query: UseInfiniteQueryResult<InfiniteData<CursorPage<T>>>;
  itemKey: (item: T) => React.Key;
  renderItem: (item: T) => React.ReactNode;
  /** 결과 건수를 보이는 목록 위 부분 */
  header?: (totalElements: number) => React.ReactNode;
  empty: React.ReactNode;
};

/** 끝에 닿으면 10개씩 이어 불러오는 손님 목록. 상세에서 돌아오면 보던 자리를 되살린다 (001 FR-007, FR-008) */
export function CursorList<T>({ query, itemKey, renderItem, header, empty }: CursorListProps<T>) {
  const { data, error, hasNextPage, isFetchingNextPage, isFetchNextPageError, fetchNextPage, refetch } = query;
  const end = useRef<HTMLDivElement>(null);
  useScrollRestore(data !== undefined);

  // 실패한 뒤에는 스크롤만으로 되풀이해 부르지 않고 다시 시도 버튼을 기다림
  const canLoadMore = hasNextPage && !isFetchingNextPage && !isFetchNextPageError;
  useEffect(() => {
    if (!canLoadMore || !end.current) {
      return;
    }
    const observer = new IntersectionObserver(([entry]) => entry.isIntersecting && void fetchNextPage());
    observer.observe(end.current);
    return () => observer.disconnect();
  }, [canLoadMore, fetchNextPage]);

  if (!data) {
    return error ? <ErrorScreen error={error} onRetry={() => void refetch()} /> : <Skeleton />;
  }
  const items = data.pages.flatMap((page) => page.items);
  return (
    <>
      {header?.(data.pages[0].totalElements ?? 0)}
      {items.length === 0 ? (
        empty
      ) : (
        <ul className="grid gap-4 md:grid-cols-2 md:gap-6">
          {items.map((item) => (
            <li key={itemKey(item)}>{renderItem(item)}</li>
          ))}
        </ul>
      )}
      <div ref={end} className="flex min-h-px justify-center py-4">
        {isFetchingNextPage && <LoaderCircle aria-label="더 불러오는 중" className="size-6 animate-spin text-text-muted" />}
        {isFetchNextPageError && !isFetchingNextPage && (
          <Button onClick={() => void fetchNextPage()}>다시 시도</Button>
        )}
      </div>
    </>
  );
}
