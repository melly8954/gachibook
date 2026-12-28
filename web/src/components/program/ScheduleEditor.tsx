'use client';

import { ApiClientError, errorKind } from '@gachibook/shared';
import { useRouter } from 'next/navigation';
import { useEffect } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { NOT_SAVED } from '@/components/form/AppForm';
import { useReplaceAfterSave } from '@/components/form/LeaveScope';
import { useMyHost } from '@/components/host/HostCenter';
import { PageHeader } from '@/components/layout/PageHeader';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useArea } from '@/lib/area/AreaProvider';
import { programPath, PROGRAMS_PATH, schedulesApi, schedulesPath, type ProgramDetail, type ScheduleDetail } from '@/lib/host/programs';

import { canAddSchedule, IncompleteProgram } from './IncompleteProgram';
import { ScheduleForm, toCopiedValues, toScheduleValues } from './ScheduleForm';

type ScheduleEditorProps = {
  program: ProgramDetail;
  /** 고칠 일정 */
  schedule?: ScheduleDetail;
  /** 복사할 일정 */
  copyFrom?: ScheduleDetail;
};

/** H-06의 등록, 복사, 수정이 함께 쓰는 화면. LeaveScope 안에 둔다 */
export function ScheduleEditor({ program, schedule, copyFrom }: ScheduleEditorProps) {
  const toast = useToast();
  const { copy } = useArea();
  const replaceAfterSave = useReplaceAfterSave();
  const suspended = Boolean(useMyHost()?.suspension);
  const list = schedulesPath(program.id);
  const api = schedulesApi(program.id) + (schedule ? `/${schedule.id}` : '');
  const { type, durationMinutes } = program;

  if (schedule && !isEditable(schedule)) {
    return <Redirect to={list} />;
  }
  return (
    <>
      <PageHeader
        title={schedule ? '일정 수정' : '일정 등록'}
        back={[
          { href: PROGRAMS_PATH, label: '프로그램' },
          { href: programPath(program.id), label: program.title },
          { href: list, label: '일정' },
        ]}
      />
      {!canAddSchedule(program) || type === null || durationMinutes === null ? (
        <IncompleteProgram program={program} />
      ) : (
        <ScheduleForm
          type={type}
          durationMinutes={durationMinutes}
          bookingCloseHours={program.bookingCloseHours}
          defaultValues={schedule ? toScheduleValues(schedule) : copyFrom && toCopiedValues(copyFrom)}
          sessionsLocked={schedule?.hasActiveBooking}
          submitLabel={schedule ? '저장' : '등록'}
          // 005 FR-003: 정지 중에는 새로 등록할 수 없지만, 있는 일정은 고칠 수 있음
          submitDisabled={!schedule && suspended}
          onSave={async (form) => {
            try {
              await apiFetch(api, { method: schedule ? 'PUT' : 'POST', json: form });
            } catch (error) {
              if (!isClosed(error)) {
                throw error;
              }
              // 고치는 사이에 시작됐거나 취소된 일정은 더 고칠 수 없어 목록으로 보냄
              toast.error(errorKind(error) === 'alreadyProcessed' ? copy.processedTitle : error.message);
              replaceAfterSave(list);
              return NOT_SAVED;
            }
            toast.success(schedule ? '일정을 저장했어요.' : '일정을 등록했어요.');
            replaceAfterSave(list);
          }}
          onReload={schedule && (async () => toScheduleValues(await apiFetch<ScheduleDetail>(api)))}
        >
          <ButtonLink href={list}>취소</ButtonLink>
        </ScheduleForm>
      )}
    </>
  );
}

/** 006 FR-007: 첫 회차가 시작됐거나 취소된 일정은 고칠 수 없음 */
const isEditable = ({ status, started }: ScheduleDetail) => status === 'UPCOMING' && !started;

const isClosed = (error: unknown): error is ApiClientError =>
  error instanceof ApiClientError && ['SCHEDULE_ALREADY_STARTED', 'ALREADY_PROCESSED'].includes(error.code ?? '');

function Redirect({ to }: { to: string }) {
  const router = useRouter();
  useEffect(() => router.replace(to), [router, to]);
  return null;
}
