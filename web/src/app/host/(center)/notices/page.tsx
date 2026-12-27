'use client';

import type { components } from '@gachibook/api-types';
import { errorKind, formatAdminDateTime } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { ChevronDown, Megaphone } from 'lucide-react';
import { useSearchParams } from 'next/navigation';
import { Suspense, useEffect, useId, useRef } from 'react';

import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { QueryView } from '@/components/list/QueryView';
import { Notice } from '@/components/member/Notice';
import { HostAudienceBadge, PinnedBadge } from '@/components/notice/NoticeBadges';
import { RichText } from '@/components/richText/RichText';
import { apiFetch } from '@/lib/api/client';
import { isInitialFilters, type ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';
import { isId } from '@/lib/route/isId';

type NoticeItem = components['schemas']['HostNoticeItem'];
type HostNotice = components['schemas']['HostNotice'];

const NOTICES_API = '/api/host/notices';
const SPEC: ListSpec = { filters: ['keyword'], sorts: [{ value: 'publishedAt,desc', label: '게시 최신순' }] };

/** H-10 공지 (010 FR-003) */
export default function Page() {
  return (
    <>
      <PageHeader title="공지" crumb="호스트 센터" />
      <Suspense>
        <NoticeList />
      </Suspense>
    </>
  );
}

/** 펼친 공지를 주소에 담는다. 펼칠 때마다 뒤로 가기가 늘지 않게 방문 기록은 쌓지 않는다 */
function changeOpen(id: number | null) {
  const query = new URLSearchParams(window.location.search);
  if (id === null) {
    query.delete('open');
  } else {
    query.set('open', String(id));
  }
  window.history.replaceState(null, '', query.size ? `?${query}` : window.location.pathname);
}

function NoticeList() {
  const control = useListParams(SPEC);
  const { page, size, filters } = control.params;
  const search = new URLSearchParams({ ...filters, page: String(page), size: String(size) }).toString();
  const query = useQuery({
    queryKey: [NOTICES_API, search],
    queryFn: () => apiFetch<PagedResult<NoticeItem>>(`${NOTICES_API}?${search}`),
    placeholderData: keepPreviousData,
  });

  const open = useSearchParams().get('open');
  const canOpen = isId(open);
  const api = `${NOTICES_API}/${open}`;
  const detail = useQuery({ queryKey: [api], queryFn: () => apiFetch<HostNotice>(api), enabled: canOpen });
  const unavailable = open !== null && (!canOpen || (detail.error !== null && errorKind(detail.error) === 'notFound'));
  const openId = canOpen && !unavailable ? Number(open) : null;
  // 알림에서 온 공지는 몇 쪽에 있는지 모르므로, 지금 쪽에 없으면 목록 위에 보임 (010 research R4)
  const outside = openId !== null && query.data !== undefined && !query.data.items.some(({ id }) => id === openId);

  const row = (notice: NoticeItem) => (
    <NoticeRow key={notice.id} notice={notice} open={notice.id === openId}>
      <QueryView query={detail}>{({ body, images }) => <RichText markdown={body} images={images} />}</QueryView>
    </NoticeRow>
  );

  return (
    <>
      {unavailable && (
        <div className="mb-4 rounded-control border border-divider">
          <Notice>볼 수 없는 공지예요</Notice>
        </div>
      )}
      {outside && (
        <div className="mb-4 overflow-hidden rounded-admin-card border border-divider bg-card">
          <QueryView query={detail}>{(notice) => <ul>{row(notice)}</ul>}</QueryView>
        </div>
      )}
      <PagedList
        caption="공지"
        control={control}
        query={query}
        filters={[{ name: 'keyword', label: '제목', placeholder: '검색어' }]}
        renderItems={(items) => <ul className="divide-y divide-divider">{items.map(row)}</ul>}
        empty={
          <EmptyState
            icon={Megaphone}
            message={isInitialFilters(control.params, SPEC) ? '아직 올라온 공지가 없어요.' : '제목에 맞는 공지가 없어요.'}
          />
        }
      />
    </>
  );
}

type NoticeRowProps = {
  notice: NoticeItem;
  open: boolean;
  /** 펼쳤을 때의 내용 */
  children: React.ReactNode;
};

function NoticeRow({ notice: { id, title, audience, pinned, publishedAt }, open, children }: NoticeRowProps) {
  const contentId = useId();
  const row = useRef<HTMLLIElement>(null);
  const openedByAddress = useRef(open);
  // 주소로 연 공지가 화면 아래에 있어도 보이게 함
  useEffect(() => {
    if (openedByAddress.current) {
      row.current?.scrollIntoView({ block: 'nearest' });
    }
  }, []);
  return (
    <li ref={row}>
      <button
        type="button"
        aria-expanded={open}
        aria-controls={open ? contentId : undefined}
        onClick={() => changeOpen(open ? null : id)}
        className="flex min-h-14 w-full items-center gap-4 px-5 py-3 text-left hover:bg-surface"
      >
        <span className={`flex min-w-0 flex-1 flex-wrap items-center gap-1.5 ${open ? 'font-bold' : ''}`}>
          {pinned && <PinnedBadge />}
          <span className="min-w-0 wrap-anywhere">{title}</span>
          {audience === 'HOST' && <HostAudienceBadge />}
        </span>
        <span className="shrink-0 text-text-muted tabular-nums">{formatAdminDateTime(publishedAt)}</span>
        <ChevronDown
          aria-hidden
          className={`size-5 shrink-0 text-text-muted transition-transform ${open ? 'rotate-180' : ''}`}
        />
      </button>
      {open && (
        <div id={contentId} className="px-5 pt-1 pb-5">
          <div className="max-w-[720px]">{children}</div>
        </div>
      )}
    </li>
  );
}
