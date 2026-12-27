'use client';

import { BANNER_LINK_LABELS, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { homeStatusTone } from '@/components/display/homeStatusTone';
import { Photo } from '@/components/display/Photo';
import { StatusBadge } from '@/components/display/StatusBadge';
import { BANNERS_API, BANNERS_PATH, formatPeriod, type AdminBanner } from '@/components/home/adminHome';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

const SPEC: ListSpec = { filters: [], sorts: [{ value: 'displayOrder,asc', label: '순서' }] };

/** A-15 배너 목록 (010 FR-001) */
export default function Page() {
  return (
    <>
      <PageHeader title="배너" crumb="CMS" actions={<NewBannerLink />} />
      <Suspense>
        <BannerList />
      </Suspense>
    </>
  );
}

function NewBannerLink() {
  return (
    <ButtonLink href={`${BANNERS_PATH}/new`} variant="primary">
      배너 등록
    </ButtonLink>
  );
}

function linkText({ link: { type, name } }: AdminBanner) {
  if (type === 'NONE') {
    return BANNER_LINK_LABELS.NONE;
  }
  return `${BANNER_LINK_LABELS[type]} · ${name ?? '삭제된 대상'}`;
}

function BannerList() {
  const control = useListParams(SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: [BANNERS_API, search],
    queryFn: () => apiFetch<PagedResult<AdminBanner>>(`${BANNERS_API}?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <PagedList
      caption="배너"
      control={control}
      query={query}
      filters={[]}
      rowKey={({ id }) => id}
      columns={[
        { key: 'displayOrder', header: '순서', align: 'right', render: ({ displayOrder }) => displayOrder },
        {
          key: 'image',
          header: '이미지',
          render: ({ image, altText }) => (
            <Photo src={image.url} alt={altText} className="my-1.5 aspect-[2/1] w-24 rounded-admin-control" lazy />
          ),
        },
        { key: 'link', header: '연결 대상', text: linkText, href: ({ id }) => `${BANNERS_PATH}/${id}` },
        { key: 'period', header: '노출 기간', render: formatPeriod },
        {
          key: 'status',
          header: '노출 상태',
          render: ({ status }) => <StatusBadge tone={homeStatusTone(status)} label={STATUS_LABELS.banner[status]} />,
        },
      ]}
      empty={<EmptyState message="아직 등록한 배너가 없습니다." action={<NewBannerLink />} />}
    />
  );
}
