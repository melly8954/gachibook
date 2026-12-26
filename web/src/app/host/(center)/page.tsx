'use client';

import { Panel } from '@/components/admin/Panel';
import { useMyHost } from '@/components/host/HostCenter';
import { PageHeader } from '@/components/layout/PageHeader';

/** H-02 첫 화면. 1차에서는 요약 영역의 자리만 둔다 (005 FR-007) */
export default function Page() {
  const host = useMyHost();
  return (
    <>
      <PageHeader title={host ? `안녕하세요, ${host.activityName} 님` : '첫 화면'} crumb="호스트 센터" />
      <Panel title="요약">
        <p className="flex h-40 items-center justify-center rounded-admin-control border border-dashed border-input-border text-text-muted">
          요약은 준비 중이에요.
        </p>
      </Panel>
    </>
  );
}
