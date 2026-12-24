import { errorKind, POLITE_COPY } from '@gachibook/shared';
import type { UseQueryResult } from '@tanstack/react-query';
import { View } from 'react-native';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useRefetchOnFocus } from '@/lib/list/useRefetchOnFocus';

import { Skeleton } from './Skeleton';

type QueryViewProps<T> = {
  query: UseQueryResult<T>;
  loading?: React.ReactNode;
  /** 수정 양식처럼 전에 받아 둔 값으로 시작하면 안 되는 화면. 서버에서 다시 받은 뒤에 보인다 */
  fresh?: boolean;
  children: (data: T) => React.ReactNode;
};

/** 서버 데이터의 불러오는 중, 실패와 다시 시도, 내용을 나누어 보인다 (001 FR-013) */
export function QueryView<T>({ query, loading = <Skeleton />, fresh = false, children }: QueryViewProps<T>) {
  const { data, error, isFetchedAfterMount, isFetching, refetch } = query;
  useRefetchOnFocus({ error, refetch });
  const usable = data !== undefined && (!fresh || isFetchedAfterMount);

  if (error && (!usable || errorKind(error) !== 'temporary')) {
    return <ErrorScreen error={error} onRetry={() => void refetch()} />;
  }
  if (!usable) {
    return loading;
  }
  return (
    <>
      {error && (
        <View accessibilityRole="alert" className="mb-4 flex-row items-center gap-3 rounded-control bg-surface px-4 py-2">
          <AppText className="flex-1">{POLITE_COPY.staleData}</AppText>
          <Button onPress={() => void refetch()} loading={isFetching}>
            다시 시도
          </Button>
        </View>
      )}
      {children(data)}
    </>
  );
}
