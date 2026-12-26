'use client';

import { useQuery } from '@tanstack/react-query';
import { useParams } from 'next/navigation';

import { LeaveScope } from '@/components/form/LeaveScope';
import { QueryView } from '@/components/list/QueryView';
import { ScheduleEditor } from '@/components/program/ScheduleEditor';
import { apiFetch } from '@/lib/api/client';
import { programApi, schedulesApi, type ProgramDetail, type ScheduleDetail } from '@/lib/host/programs';

/** H-06 일정 수정 (006 FR-004, FR-006, FR-007) */
export default function Page() {
  const { id, scheduleId } = useParams<{ id: string; scheduleId: string }>();
  const query = useQuery({
    queryKey: [programApi(id), 'schedule', scheduleId],
    queryFn: async () => {
      const [program, schedule] = await Promise.all([
        apiFetch<ProgramDetail>(programApi(id)),
        apiFetch<ScheduleDetail>(`${schedulesApi(id)}/${encodeURIComponent(scheduleId)}`),
      ]);
      return { program, schedule };
    },
  });
  return (
    <LeaveScope>
      <QueryView query={query} fresh>
        {({ program, schedule }) => <ScheduleEditor key={schedule.id} program={program} schedule={schedule} />}
      </QueryView>
    </LeaveScope>
  );
}
