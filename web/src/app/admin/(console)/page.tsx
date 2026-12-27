import { PageHeader } from '@/components/layout/PageHeader';

/** A-02 대시보드. 1차에는 지표 없이 자리만 둔다 (011 FR-002) */
export default function Page() {
  return (
    <>
      <PageHeader title="대시보드" crumb="관리자 콘솔" />
      <div className="flex min-h-90 items-center justify-center rounded-admin-card border border-divider bg-card text-text-muted">
        표시할 지표가 없습니다.
      </div>
    </>
  );
}
