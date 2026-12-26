'use client';

import { useQuery } from '@tanstack/react-query';
import { useParams, useSearchParams } from 'next/navigation';
import { Suspense } from 'react';

import { LeaveScope } from '@/components/form/LeaveScope';
import { QueryView } from '@/components/list/QueryView';
import { ScheduleEditor } from '@/components/program/ScheduleEditor';
import { apiFetch } from '@/lib/api/client';
import { programApi, schedulesApi, type ProgramDetail, type ScheduleDetail } from '@/lib/host/programs';

/** H-06 일정 등록. `copyFrom`이 있으면 그 일정을 복사한다 (006 FR-004) */
export default function Page() {
  return (
    <LeaveScope>
      <Suspense>
        <NewSchedule />
      </Suspense>
    </LeaveScope>
  );
}

function NewSchedule() {
  const { id } = useParams<{ id: string }>();
  const copyFrom = useSearchParams().get('copyFrom');
  const query = useQuery({
    queryKey: [programApi(id), 'new-schedule', copyFrom],
    queryFn: async () => {
      const [program, copied] = await Promise.all([
        apiFetch<ProgramDetail>(programApi(id)),
        copyFrom ? apiFetch<ScheduleDetail>(`${schedulesApi(id)}/${encodeURIComponent(copyFrom)}`) : undefined,
      ]);
      return { program, copied };
    },
  });
  return (
    <QueryView query={query} fresh>
      {({ program, copied }) => <ScheduleEditor program={program} copyFrom={copied} />}
    </QueryView>
  );
}
