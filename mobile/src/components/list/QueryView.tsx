import { errorKind, POLITE_COPY } from '@gachibook/shared';
import type { UseQueryResult } from '@tanstack/react-query';
import { useState } from 'react';
import { View } from 'react-native';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { SectionError } from '@/components/error/SectionError';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useRefetchOnFocus } from '@/lib/list/useRefetchOnFocus';

import { Skeleton } from './Skeleton';

type QueryViewProps<T> = {
  query: UseQueryResult<T>;
  loading?: React.ReactNode;
  /** 수정 양식처럼 전에 받아 둔 값으로 시작하면 안 되는 화면. 서버에서 다시 받은 뒤에 보인다 */
  fresh?: boolean;
  /** 내용이 스스로 스크롤과 여백을 갖는 화면. 불러오는 중과 실패의 안내에만 여백을 둔다 */
  padded?: boolean;
  /** 화면의 한 영역. 실패하면 화면 전체의 오류 대신 그 자리에 안내한다 */
  section?: boolean;
  children: (data: T) => React.ReactNode;
};

/** 서버 데이터의 불러오는 중, 실패와 다시 시도, 내용을 나누어 보인다 (001 FR-013) */
export function QueryView<T>({
  query,
  loading = <Skeleton />,
  fresh = false,
  padded = false,
  section = false,
  children,
}: QueryViewProps<T>) {
  const { data, dataUpdatedAt, error, isFetching, refetch } = query;
  const [openedAt] = useState(() => Date.now());
  useRefetchOnFocus({ error, refetch });
  // 다시 로그인하면 받은 횟수가 0부터 다시 세어지므로 isFetchedAfterMount 대신 받은 시각을 비교
  const usable = data !== undefined && (!fresh || dataUpdatedAt >= openedAt);

  const inset = (content: React.ReactNode) => (padded ? <View className="flex-1 p-4">{content}</View> : content);

  if (error && (!usable || errorKind(error) !== 'temporary')) {
    if (section && errorKind(error) !== 'login') {
      return <SectionError onRetry={() => void refetch()} loading={isFetching} />;
    }
    return inset(<ErrorScreen error={error} onRetry={() => void refetch()} />);
  }
  if (!usable) {
    return inset(loading);
  }
  return (
    <>
      {error && (
        <View accessibilityRole="alert" className={`mb-4 flex-row items-center gap-3 rounded-control bg-surface px-4 py-2 ${padded ? 'mx-4 mt-4' : ''}`}>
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
