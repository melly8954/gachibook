import type { InfiniteData, UseInfiniteQueryResult } from '@tanstack/react-query';
import { useEffect } from 'react';
import { ActivityIndicator, FlatList, ScrollView, View } from 'react-native';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { Button } from '@/components/ui/Button';
import { useRefetchOnFocus } from '@/lib/list/useRefetchOnFocus';
import { useColors } from '@/lib/theme/useColors';

import { Skeleton } from './Skeleton';

export type CursorPage<T> = { items: T[]; nextCursor: string | null; totalElements: number | null };

type CursorListProps<T> = {
  query: UseInfiniteQueryResult<InfiniteData<CursorPage<T>>>;
  itemKey: (item: T) => string;
  renderItem: (item: T) => React.ReactElement;
  /** 결과 건수를 보이는 목록 위 부분 */
  header?: (totalElements: number) => React.ReactElement;
  empty: React.ReactElement;
  /** 줄마다 구분선을 갖는 목록. 항목 사이를 띄우지 않는다 */
  divided?: boolean;
  /** 끝까지 불러온 목록 아래에 두는 안내 */
  footer?: React.ReactElement;
};

/** 끝에 닿으면 10개씩 이어 불러오는 손님 목록. `scroll={false}`인 Screen 안에 둔다 (001 FR-007) */
export function CursorList<T>({
  query,
  itemKey,
  renderItem,
  header,
  empty,
  divided = false,
  footer,
}: CursorListProps<T>) {
  const { data, error, hasNextPage, isFetching, isFetchingNextPage, isFetchNextPageError, fetchNextPage, refetch } =
    query;
  const colors = useColors();
  useRefetchOnFocus({ error, refetch });

  // 이어 부르는 사이에 자리가 바뀐 항목은 두 쪽에 들 수 있음 (007 research R4)
  const items = [
    ...new Map((data?.pages ?? []).flatMap((page) => page.items).map((item) => [itemKey(item), item])).values(),
  ];
  // 실패한 뒤에는 되풀이해 부르지 않고 다시 시도 버튼을 기다림
  const canLoadMore = hasNextPage && !isFetching && !isFetchNextPageError;
  // 다음 쪽이 있어도 앞 쪽이 빌 수 있는데, 빈 목록은 끝에 닿았다고 알리지 않음 (007 research R2)
  const isEmptySoFar = data !== undefined && items.length === 0;
  useEffect(() => {
    if (isEmptySoFar && canLoadMore) {
      void fetchNextPage();
    }
  }, [isEmptySoFar, canLoadMore, fetchNextPage]);

  if (!data) {
    return (
      <ScrollView contentContainerClassName="grow p-4">
        {error ? <ErrorScreen error={error} onRetry={() => void refetch()} /> : <Skeleton />}
      </ScrollView>
    );
  }
  return (
    <FlatList
      data={items}
      keyExtractor={itemKey}
      renderItem={({ item }) => renderItem(item)}
      ListHeaderComponent={header?.(data.pages[0].totalElements ?? 0)}
      ListEmptyComponent={hasNextPage ? undefined : empty}
      ItemSeparatorComponent={divided ? undefined : Gap}
      ListFooterComponent={
        <View className="min-h-4 items-center py-4">
          {footer}
          {isFetchingNextPage && (
            <ActivityIndicator accessibilityLabel="더 불러오는 중" color={colors.textMuted} size="large" />
          )}
          {isFetchNextPageError && !isFetchingNextPage && (
            <Button onPress={() => void fetchNextPage()}>다시 시도</Button>
          )}
        </View>
      }
      onEndReached={() => canLoadMore && void fetchNextPage()}
      onEndReachedThreshold={0.5}
      contentContainerClassName="grow p-4"
      keyboardShouldPersistTaps="handled"
    />
  );
}

const Gap = () => <View className="h-4" />;
