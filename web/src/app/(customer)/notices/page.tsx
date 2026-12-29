'use client';

import type { components } from '@gachibook/api-types';
import { formatDateTime, KEYWORD_MAX_LENGTH, normalizeSearch } from '@gachibook/shared';
import { useInfiniteQuery } from '@tanstack/react-query';
import { Megaphone, Search, SearchX } from 'lucide-react';
import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { Suspense } from 'react';

import { controlClass } from '@/components/form/fieldStyle';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { ListConditions, ResultCount } from '@/components/list/ListConditions';
import { PinnedBadge } from '@/components/notice/NoticeBadges';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';

type NoticeItem = components['schemas']['PublicNoticeItem'];

const NOTICES_API = '/api/notices';

/** C-12 공지 목록 (010 FR-003) */
export default function Page() {
  return (
    <div className="mx-auto max-w-[760px]">
      <ScreenHeader title="공지사항" />
      <Suspense>
        <Notices />
      </Suspense>
    </div>
  );
}

function Notices() {
  const keyword = normalizeSearch(useSearchParams().get('keyword') ?? '').slice(0, KEYWORD_MAX_LENGTH);
  const query = useInfiniteQuery({
    queryKey: [NOTICES_API, keyword],
    queryFn: ({ pageParam }) => {
      const search = new URLSearchParams({ ...(keyword && { keyword }), ...(pageParam && { cursor: pageParam }) });
      return apiFetch<CursorPage<NoticeItem>>(`${NOTICES_API}?${search}`);
    },
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  // 방문 기록을 쌓지 않고 주소의 검색어를 바꿈 (007 research R10)
  const search = (text: string) => {
    const next = normalizeSearch(text);
    window.history.replaceState(null, '', next ? `?${new URLSearchParams({ keyword: next })}` : window.location.pathname);
    window.scrollTo(0, 0);
  };
  const reset = () => search('');
  const hasPinned = query.data?.pages.some((page) => page.items.some(({ pinned }) => pinned)) ?? false;

  return (
    <>
      <form
        role="search"
        className="relative mb-4"
        onSubmit={(event) => {
          event.preventDefault();
          search(String(new FormData(event.currentTarget).get('keyword')));
        }}
      >
        <Search aria-hidden className="pointer-events-none absolute top-3 left-4 size-6 text-text-muted" />
        <input
          // 검색어를 해제하거나 뒤로 가면 칸의 값도 주소에 맞게 다시 채움
          key={keyword}
          type="search"
          name="keyword"
          aria-label="공지 제목 검색"
          placeholder="제목 검색"
          defaultValue={keyword}
          maxLength={KEYWORD_MAX_LENGTH}
          autoComplete="off"
          enterKeyHint="search"
          className={`${controlClass(false)} pl-12`}
        />
      </form>
      <CursorList
        key={keyword}
        query={query}
        itemKey={({ id }) => id}
        endText="모든 공지를 다 봤어요"
        listClass="border-t border-divider"
        header={(total) => (
          <div className="mb-4 flex items-center justify-between gap-4">
            <div className="min-w-0 flex-1">
              <ListConditions conditions={keyword ? [{ label: `제목: ${keyword}`, onRemove: reset }] : []} />
            </div>
            <ResultCount value={total} />
          </div>
        )}
        renderItem={(notice) => <NoticeRow notice={notice} hasPinned={hasPinned} />}
        empty={
          keyword ? (
            <EmptyState
              icon={SearchX}
              message="제목에 맞는 공지가 없어요."
              action={<Button onClick={reset}>전체 공지 보기</Button>}
            />
          ) : (
            <EmptyState icon={Megaphone} message="아직 올라온 공지가 없어요." />
          )
        }
      />
    </>
  );
}

type NoticeRowProps = {
  notice: NoticeItem;
  /** 보이는 목록에 고정 공지가 있는지. 없으면 고정 표시 칸을 두지 않는다 */
  hasPinned: boolean;
};

/** 넓은 화면은 고정 표시, 제목, 일시를 칸으로 맞추고, 휴대폰 폭은 제목 아래에 일시와 고정 표시를 둔다 (ui-design 8장) */
function NoticeRow({ notice: { id, title, pinned, publishedAt }, hasPinned }: NoticeRowProps) {
  return (
    <Link
      href={`/notices/${id}`}
      className="flex min-h-14 flex-col justify-center gap-1 border-b border-divider py-3 md:flex-row md:items-center md:justify-start md:gap-0"
    >
      {hasPinned && <span className="flex w-14 shrink-0 max-md:hidden">{pinned && <PinnedBadge />}</span>}
      <span className="min-w-0 wrap-anywhere md:flex-1 md:pr-6">{title}</span>
      <span className="flex items-center gap-1.5 text-caption text-text-muted tabular-nums md:w-40 md:shrink-0">
        {pinned && (
          <span className="flex md:hidden">
            <PinnedBadge />
          </span>
        )}
        {/* 연도가 붙어 두 줄이 되어도 오전·오후와 시각이 갈리지 않게 함 */}
        {formatDateTime(publishedAt).replace(/ (?=\S+$)/, '\u00a0')}
      </span>
    </Link>
  );
}
