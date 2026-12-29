'use client';

import type { components } from '@gachibook/api-types';
import { formatDateTime } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { RichText } from '@/components/richText/RichText';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { returnToList, useLastListHref } from '@/lib/list/listReturn';

const NOTICES_PATH = '/notices';

export function NoticeDetail({ id }: { id: string }) {
  const api = `/api/notices/${id}`;
  const query = useQuery({
    queryKey: [api],
    queryFn: () => apiFetch<components['schemas']['PublicNotice']>(api),
  });
  return (
    <div className="mx-auto max-w-[760px]">
      {/* 넓은 화면은 제목 위의 링크와 공지 제목이 화면 제목을 대신함 */}
      <ScreenHeader title="공지사항" wideTitle={null} parent={{ href: NOTICES_PATH, label: '공지사항' }} />
      <QueryView query={query}>
        {({ title, publishedAt, body, images }) => (
          <article>
            <header className="mb-5 flex flex-col gap-1.5 border-b border-divider pb-5">
              <h2 className="text-title wrap-anywhere md:text-display">{title}</h2>
              <p className="text-caption text-text-muted">{formatDateTime(publishedAt)}</p>
            </header>
            <RichText markdown={body} images={images} />
            <ToList />
          </article>
        )}
      </QueryView>
    </div>
  );
}

/** 긴 공지를 다 읽은 자리에서 보던 목록으로 돌아가는 버튼. 휴대폰 폭은 뒤로 가기가 같은 일을 한다 (010 C-13) */
function ToList() {
  return (
    <div className="mt-8 flex justify-center border-t border-divider pt-6 max-md:hidden">
      <ButtonLink
        href={useLastListHref(NOTICES_PATH)}
        className="min-w-40"
        onClick={() => returnToList(NOTICES_PATH)}
      >
        목록으로
      </ButtonLink>
    </div>
  );
}
