'use client';

import { useInfiniteQuery } from '@tanstack/react-query';
import Link from 'next/link';

import { Photo } from '@/components/display/Photo';
import { StatusBadge } from '@/components/display/StatusBadge';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { ListConditions, ResultCount } from '@/components/list/ListConditions';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';

export default function Page() {
  const query = useInfiniteQuery({
    queryKey: ['e2e-items'],
    queryFn: ({ pageParam }) =>
      apiFetch<CursorPage<string>>(`/api/e2e/items${pageParam ? `?cursor=${encodeURIComponent(pageParam)}` : ''}`),
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  return (
    <>
      <ScreenHeader title="목록" />
      <CursorList
        query={query}
        itemKey={(item) => item}
        endText="모든 항목을 다 봤어요"
        header={(total) => (
          <>
            <ListConditions conditions={[{ label: '공예', onRemove: () => undefined }]} onReset={() => undefined} />
            <ResultCount value={total} />
          </>
        )}
        renderItem={(item) => (
          <Link href="/e2e/theme" className="block overflow-hidden rounded-card border border-divider bg-card shadow-card">
            <Photo src={null} alt="대표 사진" className="h-40 w-full" />
            <span className="flex items-center justify-between p-4">
              <span className="text-subtitle">{item}</span>
              <StatusBadge tone="green" label="예약됐어요" />
            </span>
          </Link>
        )}
        empty={<EmptyState message="조건에 맞는 항목이 없어요." action={<Button>조건 바꾸기</Button>} />}
      />
    </>
  );
}
