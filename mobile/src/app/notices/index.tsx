import type { components } from '@gachibook/api-types';
import { formatDay, KEYWORD_MAX_LENGTH, normalizeSearch } from '@gachibook/shared';
import { useInfiniteQuery } from '@tanstack/react-query';
import { useLocalSearchParams, useRouter } from 'expo-router';
import Megaphone from 'lucide-react-native/icons/megaphone';
import SearchX from 'lucide-react-native/icons/search-x';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { StatusBadge } from '@/components/display/StatusBadge';
import { Screen } from '@/components/layout/Screen';
import { AppliedConditions } from '@/components/list/AppliedConditions';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { SearchInput } from '@/components/list/SearchInput';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useRefetchOnForeground } from '@/lib/list/useRefetchOnForeground';

type NoticeItem = components['schemas']['PublicNoticeItem'];

const NOTICES_API = '/api/notices';

/** C-12 공지 목록 (010 FR-003) */
export default function NoticesScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ keyword?: string | string[] }>();
  const keyword = normalizeSearch([params.keyword].flat()[0] ?? '').slice(0, KEYWORD_MAX_LENGTH);
  const query = useInfiniteQuery({
    queryKey: [NOTICES_API, keyword],
    queryFn: ({ pageParam }) => {
      const search = new URLSearchParams({ ...(keyword && { keyword }), ...(pageParam && { cursor: pageParam }) });
      return apiFetch<CursorPage<NoticeItem>>(`${NOTICES_API}?${search}`);
    },
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  useRefetchOnForeground(query);
  const search = (text: string) => router.setParams({ keyword: normalizeSearch(text) || undefined });
  const reset = () => search('');

  return (
    <Screen title="공지사항" scroll={false}>
      <View className="px-4 pt-4">
        {/* 검색어를 해제하면 칸의 값도 다시 채움 */}
        <TitleSearch key={keyword} keyword={keyword} onSearch={search} />
      </View>
      <View className="flex-1">
        <CursorList
          // 검색어가 바뀌면 목록의 처음부터 보임
          key={keyword}
          query={query}
          itemKey={({ id }) => String(id)}
          divided
          header={(total) => (
            <View className="border-b border-divider">
              <AppliedConditions
                conditions={keyword ? [{ label: `제목: ${keyword}`, onRemove: reset }] : []}
                totalElements={total}
                sortLabel="최신순"
              />
            </View>
          )}
          renderItem={(notice) => <NoticeRow notice={notice} />}
          empty={
            keyword ? (
              <EmptyState
                icon={SearchX}
                message="제목에 맞는 공지가 없어요."
                action={<Button onPress={reset}>전체 공지 보기</Button>}
              />
            ) : (
              <EmptyState icon={Megaphone} message="아직 올라온 공지가 없어요." />
            )
          }
        />
      </View>
    </Screen>
  );
}

function TitleSearch({ keyword, onSearch }: { keyword: string; onSearch: (text: string) => void }) {
  const [text, setText] = useState(keyword);
  return (
    <SearchInput
      label="공지 제목 검색"
      placeholder="제목 검색"
      value={text}
      onChangeText={setText}
      onSubmit={() => onSearch(text)}
    />
  );
}

function NoticeRow({ notice: { id, title, pinned, publishedAt } }: { notice: NoticeItem }) {
  const router = useRouter();
  return (
    <Pressable
      accessibilityRole="link"
      onPress={() => router.push({ pathname: '/notices/[id]', params: { id } })}
      className="min-h-14 justify-center gap-1 border-b border-divider py-3"
    >
      <View className="flex-row items-start gap-1.5">
        {pinned && <StatusBadge tone="yellow" label="고정" />}
        <AppText className="flex-1">{title}</AppText>
      </View>
      <AppText variant="caption" tone="muted">
        {formatDay(publishedAt)}
      </AppText>
    </Pressable>
  );
}
