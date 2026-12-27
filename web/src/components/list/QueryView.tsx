'use client';

import { errorKind } from '@gachibook/shared';
import type { UseQueryResult } from '@tanstack/react-query';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { SectionError } from '@/components/error/SectionError';
import { Button } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';

import { Skeleton } from './Skeleton';

type QueryViewProps<T> = {
  query: UseQueryResult<T>;
  loading?: React.ReactNode;
  /** 수정 양식처럼 전에 받아 둔 값으로 시작하면 안 되는 화면. 서버에서 다시 받은 뒤에 보인다 */
  fresh?: boolean;
  /** 화면의 한 영역. 실패하면 화면 전체의 오류 대신 그 자리에 안내한다 */
  section?: boolean;
  children: (data: T) => React.ReactNode;
};

/** 서버 데이터의 불러오는 중, 실패와 다시 시도, 내용을 나누어 보인다 (001 FR-013) */
export function QueryView<T>({ query, loading = <Skeleton />, fresh = false, section = false, children }: QueryViewProps<T>) {
  const { copy } = useArea();
  const { data, error, isFetchedAfterMount, refetch } = query;
  const usable = data !== undefined && (!fresh || isFetchedAfterMount);
  const kind = error && errorKind(error);

  // 로그인이 끝난 오류는 ApiProvider가 안내하므로, 입력하던 양식이 사라지지 않게 받아 둔 내용을 그대로 둠 (001 FR-009)
  if (error && (!usable || (kind !== 'temporary' && kind !== 'login'))) {
    if (section && kind !== 'login') {
      return <SectionError onRetry={() => void refetch()} loading={query.isFetching} />;
    }
    return <ErrorScreen error={error} onRetry={() => void refetch()} />;
  }
  if (!usable) {
    return loading;
  }
  return (
    <>
      {kind === 'temporary' && (
        <div role="alert" className="mb-4 flex items-center justify-between gap-3 rounded-control bg-surface px-4 py-2">
          {copy.staleData}
          <Button onClick={() => void refetch()} loading={query.isFetching}>
            다시 시도
          </Button>
        </div>
      )}
      {children(data)}
    </>
  );
}
