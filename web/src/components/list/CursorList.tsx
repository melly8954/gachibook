'use client';

import type { InfiniteData, UseInfiniteQueryResult } from '@tanstack/react-query';
import { useEffect } from 'react';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { Button } from '@/components/ui/Button';
import { useListReturn } from '@/lib/list/listReturn';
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
  /** 이어서 불러온 목록이 끝났을 때의 안내. 예: 모든 프로그램을 다 봤어요 */
  endText?: string;
  /** 항목의 배치. 없으면 카드이고, 넓은 화면에서 2열이다 */
  listClass?: string;
};

/** "더보기"를 누르면 이어 불러오는 손님 목록. 상세에서 돌아오면 보던 자리를 되살린다 (001 FR-007, FR-008) */
export function CursorList<T>({
  query,
  itemKey,
  renderItem,
  header,
  empty,
  endText,
  listClass = 'grid gap-4 md:grid-cols-2 md:gap-6',
}: CursorListProps<T>) {
  const { data, error, hasNextPage, isFetchingNextPage, isFetchNextPageError, fetchNextPage, refetch } = query;
  useScrollRestore(data !== undefined);
  useListReturn(data !== undefined);

  // 앞 쪽이 비어도 다음 쪽이 있을 수 있어, 보일 것이 생길 때까지 이어 부름 (007 research R2)
  const isBlank = data?.pages.every((page) => page.items.length === 0) ?? false;
  const skipsBlank = isBlank && hasNextPage && !isFetchingNextPage && !isFetchNextPageError;
  useEffect(() => {
    if (skipsBlank) {
      void fetchNextPage();
    }
  }, [skipsBlank, fetchNextPage]);

  if (!data) {
    return error ? <ErrorScreen error={error} onRetry={() => void refetch()} /> : <Skeleton />;
  }
  // 이어 부르는 사이에 자리가 바뀐 항목은 두 쪽에 들 수 있음 (007 research R4)
  const items = [...new Map(data.pages.flatMap((page) => page.items).map((item) => [itemKey(item), item])).values()];
  const total = data.pages[0].totalElements ?? 0;
  return (
    <>
      {header?.(total)}
      {items.length === 0 ? (
        !hasNextPage && empty
      ) : (
        <ul className={listClass}>
          {items.map((item) => (
            <li key={itemKey(item)}>{renderItem(item)}</li>
          ))}
        </ul>
      )}
      {hasNextPage ? (
        <div className="flex flex-col items-center gap-3 py-8">
          {items.length > 0 && <SeenCount seen={items.length} total={Math.max(total, items.length)} />}
          <Button loading={isFetchingNextPage} onClick={() => void fetchNextPage()}>
            {isFetchNextPageError ? '다시 시도' : '더보기'}
          </Button>
        </div>
      ) : (
        endText && data.pages.length > 1 && items.length > 0 && (
          <p role="status" className="py-8 text-center text-text-muted">
            {endText}
          </p>
        )
      )}
    </>
  );
}

function SeenCount({ seen, total }: { seen: number; total: number }) {
  return (
    <>
      <p role="status" className="text-text-muted">
        {`${total.toLocaleString('ko-KR')}개 중 ${seen.toLocaleString('ko-KR')}개를 봤어요`}
      </p>
      <div aria-hidden className="h-1 w-[200px] overflow-hidden rounded-pill bg-divider">
        <div className="h-full bg-primary-fill" style={{ width: `${(seen / total) * 100}%` }} />
      </div>
    </>
  );
}
