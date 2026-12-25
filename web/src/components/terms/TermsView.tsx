'use client';

import type { components } from '@gachibook/api-types';
import { formatDate, TERMS_KINDS, TERMS_STATUS_LABELS, type TermsType } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { useEffect, useRef } from 'react';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { RichText } from '@/components/richText/RichText';
import { apiFetch } from '@/lib/api/client';

type Terms = components['schemas']['PublicTerms'];

type TermsViewProps = {
  type: TermsType;
  /** 시행 예정 버전을 보려는지. 그 버전이 없으면 현재 버전을 보인다 */
  wantsUpcoming: boolean;
};

/** 약관 종류와 버전을 바꿔 보는 화면. 바꿔 본 만큼 뒤로 가기를 누르지 않게 방문 기록을 쌓지 않는다 */
export function TermsView({ type, wantsUpcoming }: TermsViewProps) {
  const path = `/api/terms/${type}`;
  const query = useQuery({ queryKey: [path], queryFn: () => apiFetch<Terms>(path) });
  const kinds = useRef<HTMLElement>(null);
  // 좁은 화면에서 고른 종류가 화면 밖에 있지 않게 함
  useEffect(() => {
    const selected = kinds.current?.querySelector<HTMLElement>('[aria-current]');
    if (kinds.current && selected) {
      kinds.current.scrollLeft = selected.offsetLeft - 16;
    }
  }, [type]);
  return (
    <div className="mx-auto max-w-[720px]">
      <ScreenHeader title="약관" />
      <nav
        ref={kinds}
        aria-label="약관 종류"
        className="relative -mx-4 mb-3 flex gap-2 overflow-x-auto px-4 [scrollbar-width:none] md:mx-0 md:px-0"
      >
        {TERMS_KINDS.map((kind) => (
          <Link
            key={kind.type}
            href={`/terms/${kind.slug}`}
            replace
            aria-current={kind.type === type ? 'page' : undefined}
            className="group flex h-12 shrink-0 items-center"
          >
            <span className="flex h-9 items-center rounded-pill whitespace-nowrap border border-divider bg-background px-3.5 group-aria-[current]:border-primary-fill group-aria-[current]:bg-selected group-aria-[current]:text-selected-text">
              {kind.label}
            </span>
          </Link>
        ))}
      </nav>
      <QueryView query={query}>
        {({ current, upcoming }) => {
          const upcomingShown = wantsUpcoming && upcoming !== null;
          const shown = upcomingShown ? upcoming : current;
          return (
            <>
              {upcoming && <VersionTabs type={type} upcomingShown={upcomingShown} />}
              <div className="mb-6 text-caption text-text-muted">
                <p>
                  <span className="font-bold">버전 {shown.versionNo}</span>
                  <span aria-hidden> · </span>
                  <span>
                    {formatDate(shown.effectiveDate)}부터 {upcomingShown ? '시행돼요.' : '시행 중이에요.'}
                  </span>
                </p>
                {upcoming && !upcomingShown && <p>바뀐 내용은 {formatDate(upcoming.effectiveDate)}에 시행돼요.</p>}
              </div>
              <article>
                <RichText markdown={shown.body} />
              </article>
            </>
          );
        }}
      </QueryView>
    </div>
  );
}

function VersionTabs({ type, upcomingShown }: { type: TermsType; upcomingShown: boolean }) {
  const slug = TERMS_KINDS.find((kind) => kind.type === type)?.slug;
  const tabs = [
    { label: TERMS_STATUS_LABELS.CURRENT, href: `/terms/${slug}`, selected: !upcomingShown },
    { label: TERMS_STATUS_LABELS.UPCOMING, href: `/terms/${slug}?version=upcoming`, selected: upcomingShown },
  ];
  return (
    <nav aria-label="버전" className="mb-4 flex border-b border-divider">
      {tabs.map(({ label, href, selected }) => (
        <Link
          key={href}
          href={href}
          replace
          aria-current={selected ? 'page' : undefined}
          className="-mb-px flex h-12 flex-1 items-center justify-center border-b-2 border-transparent text-text-muted aria-[current]:border-primary aria-[current]:font-bold aria-[current]:text-text"
        >
          {label}
        </Link>
      ))}
    </nav>
  );
}
