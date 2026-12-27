'use client';

import type { components } from '@gachibook/api-types';
import { formatDay } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft } from 'lucide-react';
import Link from 'next/link';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { RichText } from '@/components/richText/RichText';
import { apiFetch } from '@/lib/api/client';

export function NoticeDetail({ id }: { id: string }) {
  const api = `/api/notices/${id}`;
  const query = useQuery({
    queryKey: [api],
    queryFn: () => apiFetch<components['schemas']['PublicNotice']>(api),
  });
  return (
    <div className="mx-auto max-w-[760px]">
      <ScreenHeader title="공지사항" />
      <QueryView query={query}>
        {({ title, publishedAt, body, images }) => (
          <article>
            {/* 휴대폰 폭에서는 위쪽 바의 뒤로 가기가 같은 일을 함 */}
            <Link href="/notices" className="mb-4 inline-flex items-center gap-1 font-bold text-primary max-md:hidden">
              <ArrowLeft aria-hidden className="size-4" />
              공지 목록
            </Link>
            <header className="mb-5 flex flex-col gap-1.5 border-b border-divider pb-5">
              <h2 className="text-title wrap-anywhere">{title}</h2>
              <p className="text-caption text-text-muted">{formatDay(publishedAt)}</p>
            </header>
            <RichText markdown={body} images={images} />
          </article>
        )}
      </QueryView>
    </div>
  );
}
