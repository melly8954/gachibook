import type { InfiniteData, UseInfiniteQueryResult } from '@tanstack/react-query';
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
};

/** 끝에 닿으면 10개씩 이어 불러오는 손님 목록. `scroll={false}`인 Screen 안에 둔다 (001 FR-007) */
export function CursorList<T>({ query, itemKey, renderItem, header, empty }: CursorListProps<T>) {
  const { data, error, hasNextPage, isFetching, isFetchingNextPage, isFetchNextPageError, fetchNextPage, refetch } =
    query;
  const colors = useColors();
  useRefetchOnFocus({ error, refetch });

  if (!data) {
    return (
      <ScrollView contentContainerClassName="grow p-4">
        {error ? <ErrorScreen error={error} onRetry={() => void refetch()} /> : <Skeleton />}
      </ScrollView>
    );
  }
  return (
    <FlatList
      data={data.pages.flatMap((page) => page.items)}
      keyExtractor={itemKey}
      renderItem={({ item }) => renderItem(item)}
      ListHeaderComponent={header?.(data.pages[0].totalElements ?? 0)}
      ListEmptyComponent={empty}
      ItemSeparatorComponent={Gap}
      ListFooterComponent={
        <View className="min-h-4 items-center py-4">
          {isFetchingNextPage && (
            <ActivityIndicator accessibilityLabel="더 불러오는 중" color={colors.textMuted} size="large" />
          )}
          {isFetchNextPageError && !isFetchingNextPage && (
            <Button onPress={() => void fetchNextPage()}>다시 시도</Button>
          )}
        </View>
      }
      // 실패한 뒤에는 스크롤만으로 되풀이해 부르지 않고 다시 시도 버튼을 기다림
      onEndReached={() => hasNextPage && !isFetching && !isFetchNextPageError && void fetchNextPage()}
      onEndReachedThreshold={0.5}
      contentContainerClassName="grow p-4"
      keyboardShouldPersistTaps="handled"
    />
  );
}

const Gap = () => <View className="h-4" />;
