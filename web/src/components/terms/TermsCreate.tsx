'use client';

import { ApiClientError, asFieldError, errorKind, type TermsType } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { TriangleAlert } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { Forbidden } from '@/components/error/Forbidden';
import { useToast } from '@/components/feedback/Toast';
import { PageHeader } from '@/components/layout/PageHeader';
import type { PagedResult } from '@/components/list/PagedList';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';

import { TERMS_API, termsListPath, type AdminTermsSummary } from './adminTerms';
import { TermsForm, type TermsValues } from './TermsForm';

type Rejected = { type: TermsType; upcomingId: number };

export function TermsCreate({ initialType }: { initialType: TermsType }) {
  const router = useRouter();
  const toast = useToast();
  const [rejected, setRejected] = useState<Rejected | null>(null);
  const { error: latestError } = useLatestVersions(initialType);

  const create = async (values: TermsValues) => {
    try {
      await apiFetch(TERMS_API, { method: 'POST', json: values });
    } catch (error) {
      const upcomingId = upcomingIdOf(error);
      if (upcomingId !== null) {
        setRejected({ type: values.type, upcomingId });
      }
      throw asFieldError(error, 'TERMS_UPCOMING_EXISTS', 'type');
    }
    toast.success('새 버전을 등록했습니다.');
    // 이탈 경고가 쌓아 둔 방문 기록을 목록으로 바꿈
    router.replace(termsListPath(values.type));
  };

  // 양식은 서버 데이터 없이도 그려지므로, 권한이 없으면 긴 본문을 쓰기 전에 알림 (002 FR-003)
  if (latestError && errorKind(latestError) === 'forbidden') {
    return <Forbidden />;
  }
  return (
    <>
      <PageHeader title="약관 새 버전 등록" crumb="CMS" back={{ href: termsListPath(initialType), label: '약관' }} />
      <TermsForm
        defaultValues={{ type: initialType, effectiveDate: '', body: '' }}
        onSubmit={create}
        submitLabel="등록"
        cancelHref={termsListPath(initialType)}
        notice={(type) => (
          <UpcomingNotice type={type} rejectedId={rejected?.type === type ? rejected.upcomingId : undefined} />
        )}
      />
    </>
  );
}

// 003 FR-002: 종류마다 시행 예정 버전은 하나. 긴 본문을 다 쓴 뒤에 거절되지 않게 종류를 고를 때 미리 알림
function UpcomingNotice({ type, rejectedId }: { type: TermsType; rejectedId?: number }) {
  const { data } = useLatestVersions(type);
  const upcomingId = rejectedId ?? data?.items.find(({ status }) => status === 'UPCOMING')?.id;
  if (upcomingId === undefined) {
    return null;
  }
  return (
    <div role="status" className="flex items-center gap-3 rounded-admin-card border border-warning bg-card px-4 py-3">
      <TriangleAlert aria-hidden className="size-5 shrink-0 text-warning" />
      <div className="flex-1">
        <p className="font-bold text-warning">이 종류에는 시행 예정 버전이 이미 있습니다.</p>
        <p>새로 등록할 수 없습니다. 시행 예정 버전을 고치십시오.</p>
      </div>
      <ButtonLink href={`/admin/terms/${upcomingId}/edit`}>시행 예정 버전 수정</ButtonLink>
    </div>
  );
}

// 시행 예정 버전은 늘 번호가 가장 커서 첫 페이지에 있음
function useLatestVersions(type: TermsType) {
  const search = new URLSearchParams({ type, page: '1', size: '10', sort: 'versionNo,desc' }).toString();
  return useQuery({
    queryKey: [TERMS_API, type, search],
    queryFn: () => apiFetch<PagedResult<AdminTermsSummary>>(`${TERMS_API}?${search}`),
  });
}

function upcomingIdOf(error: unknown): number | null {
  if (!(error instanceof ApiClientError) || error.code !== 'TERMS_UPCOMING_EXISTS') {
    return null;
  }
  const id = (error.details as { upcomingId?: unknown } | null)?.upcomingId;
  return typeof id === 'number' ? id : null;
}
