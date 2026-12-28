'use client';

import { errorKind } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useSearchParams } from 'next/navigation';
import { Suspense } from 'react';

import { Forbidden } from '@/components/error/Forbidden';
import { PageHeader } from '@/components/layout/PageHeader';
import { Tabs } from '@/components/list/Tabs';
import { apiFetch } from '@/lib/api/client';

import { AccessLogTab } from './AccessLogTab';
import { ActionLogTab } from './ActionLogTab';
import { AuditChecks } from './AuditChecks';
import { FILTER_OPTIONS_API } from './auditParts';
import { PurgeLogTab } from './PurgeLogTab';
import type { AuditTab } from './useAuditList';

const TABS: Record<AuditTab, string> = { ACTION: '작업 기록', ACCESS: '접근 기록', PURGE: '파기 기록' };
const CONTENTS: Record<AuditTab, () => React.ReactNode> = {
  ACTION: ActionLogTab,
  ACCESS: AccessLogTab,
  PURGE: PurgeLogTab,
};

const isTab = (value: string | null): value is AuditTab => value !== null && Object.hasOwn(TABS, value);

/** A-26 운영 기록 (012 FR-010, FR-011) */
export default function Page() {
  // 화면의 일부가 아니라 전체를 E-02로 바꾸려고, 같은 권한이 필요한 API로 확인 (012 US1 시나리오 5)
  const { error } = useQuery({ queryKey: [FILTER_OPTIONS_API], queryFn: () => apiFetch(FILTER_OPTIONS_API) });
  if (error && errorKind(error) === 'forbidden') {
    return <Forbidden />;
  }
  return (
    <>
      <PageHeader title="운영 기록" crumb="시스템" />
      <AuditChecks />
      <Suspense>
        <Logs />
      </Suspense>
      <p className="mt-3 text-admin-caption text-text-muted">
        기록은 누구도 고치거나 지울 수 없고, 1년(운영자 계정 작업은 3년)이 지나면 자동으로 지워집니다.
      </p>
    </>
  );
}

function Logs() {
  const inAddress = useSearchParams().get('tab');
  const tab = isTab(inAddress) ? inAddress : 'ACTION';
  const Content = CONTENTS[tab];
  // 탭마다 조건이 달라 바꾸면 처음 조건으로 돌아감
  const change = (next: AuditTab) =>
    window.history.pushState(null, '', next === 'ACTION' ? window.location.pathname : `?tab=${next}`);
  return (
    <>
      <Tabs label="기록 구분" tabs={TABS} current={tab} onChange={change} />
      <Content />
    </>
  );
}
