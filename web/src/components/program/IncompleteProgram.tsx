import { EmptyState } from '@/components/list/EmptyState';
import { ButtonLink } from '@/components/ui/Button';
import { programPath, type ProgramDetail } from '@/lib/host/programs';

/** 006 FR-004: 유형과 소요 시간이 있어야 회차의 수와 겹침을 확인할 수 있어, 그 전에는 일정을 등록할 수 없다 */
export const canAddSchedule = ({ type, durationMinutes }: ProgramDetail) => type !== null && durationMinutes !== null;

export function IncompleteProgram({ program }: { program: ProgramDetail }) {
  return (
    <EmptyState
      message="프로그램의 유형과 소요 시간을 저장하면 일정을 등록할 수 있어요."
      action={
        <ButtonLink href={programPath(program.id)} variant="primary">
          유형과 소요 시간 입력
        </ButtonLink>
      }
    />
  );
}
