'use client';

import { useMyHost } from '@/components/host/HostCenter';
import { LeaveScope, useReplaceAfterSave } from '@/components/form/LeaveScope';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { QueryView } from '@/components/list/QueryView';
import { ProgramForm } from '@/components/program/ProgramForm';
import { ButtonLink } from '@/components/ui/Button';
import { programPath, PROGRAMS_PATH } from '@/lib/host/programs';
import { useCategories } from '@/lib/host/useCategories';

/** H-04 프로그램 등록 (006 FR-001) */
export default function Page() {
  // 005 FR-003: 정지 중에 주소로 바로 들어와도, 다 쓴 뒤에 거절되지 않게 미리 알림
  if (useMyHost()?.suspension) {
    return (
      <>
        <PageHeader title="프로그램 등록" back={{ href: PROGRAMS_PATH, label: '프로그램 관리' }} />
        <EmptyState
          message="활동 정지 중에는 프로그램을 등록할 수 없어요."
          action={<ButtonLink href={PROGRAMS_PATH}>프로그램 목록</ButtonLink>}
        />
      </>
    );
  }
  return (
    <LeaveScope>
      <NewProgram />
    </LeaveScope>
  );
}

function NewProgram() {
  const categories = useCategories();
  const replaceAfterSave = useReplaceAfterSave();
  return (
    <QueryView query={categories}>
      {(items) => (
        <ProgramForm
          initial={null}
          categories={items}
          suspended={false}
          onCreated={({ id }) => replaceAfterSave(programPath(id))}
        />
      )}
    </QueryView>
  );
}
