import { useInfiniteQuery } from '@tanstack/react-query';
import { useRef, useState } from 'react';
import { View } from 'react-native';

import { Photo } from '@/components/display/Photo';
import { StatusBadge } from '@/components/display/StatusBadge';
import { Screen } from '@/components/layout/Screen';
import { AppliedConditions } from '@/components/list/AppliedConditions';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';

const TOTAL = 34;

export default function DevListScreen() {
  const [filtered, setFiltered] = useState(true);
  const [empty, setEmpty] = useState(false);
  const failed = useRef(false);
  const query = useInfiniteQuery({
    queryKey: ['dev-list', empty],
    queryFn: async ({ pageParam }): Promise<CursorPage<number>> => {
      await new Promise((resolve) => setTimeout(resolve, 800));
      // 세 번째 묶음은 한 번 실패시켜 다시 시도를 확인
      if (pageParam === 20 && !failed.current) {
        failed.current = true;
        throw new Error('dev');
      }
      const count = empty ? 0 : Math.min(10, TOTAL - pageParam);
      const next = pageParam + count;
      return {
        items: Array.from({ length: count }, (_, index) => pageParam + index + 1),
        nextCursor: !empty && next < TOTAL ? String(next) : null,
        totalElements: empty ? 0 : TOTAL,
      };
    },
    initialPageParam: 0,
    getNextPageParam: ({ nextCursor }) => (nextCursor === null ? null : Number(nextCursor)),
  });
  return (
    <Screen title="목록" scroll={false}>
      <CursorList
        query={query}
        itemKey={String}
        header={(totalElements) => (
          <AppliedConditions
            conditions={
              filtered
                ? [
                    { label: '공예', onRemove: () => setFiltered(false) },
                    { label: '서울', onRemove: () => setFiltered(false) },
                  ]
                : []
            }
            onReset={() => setFiltered(false)}
            totalElements={totalElements}
            sortLabel="가까운 일정순"
          >
            {/* 끝에 닿기 전에 미리 이어 불러오므로, 몇 개씩 받았는지는 눈으로 알기 어려움 */}
            <AppText tone="muted">{`${query.data?.pages.map(({ items }) => items.length).join(' + ')}개 받음`}</AppText>
            <Button variant="text" onPress={() => setEmpty(!empty)}>
              {empty ? '채우기' : '비우기'}
            </Button>
          </AppliedConditions>
        )}
        renderItem={(item) => (
          <View className="overflow-hidden rounded-card border border-divider bg-card">
            <Photo src={null} alt="대표 사진" categoryOrder={item} className="h-36 w-full" />
            <View className="flex-row items-center justify-between p-4">
              <AppText variant="subtitle">{`프로그램 ${item}`}</AppText>
              <StatusBadge tone="green" label="예약됐어요" />
            </View>
          </View>
        )}
        empty={
          <EmptyState
            message="조건에 맞는 프로그램이 없어요."
            action={<Button onPress={() => setEmpty(false)}>조건 초기화</Button>}
          />
        }
      />
    </Screen>
  );
}
