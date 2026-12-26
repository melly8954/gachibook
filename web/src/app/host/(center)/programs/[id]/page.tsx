'use client';

import { useQuery } from '@tanstack/react-query';
import { useParams } from 'next/navigation';

import { useMyHost } from '@/components/host/HostCenter';
import { QueryView } from '@/components/list/QueryView';
import { ProgramForm } from '@/components/program/ProgramForm';
import { apiFetch } from '@/lib/api/client';
import { programApi, type ProgramDetail } from '@/lib/host/programs';
import { useCategories } from '@/lib/host/useCategories';

/** H-04 프로그램 상세와 수정 (006 FR-001~FR-003, FR-005) */
export default function Page() {
  const { id } = useParams<{ id: string }>();
  const api = programApi(id);
  const suspended = Boolean(useMyHost()?.suspension);
  const program = useQuery({ queryKey: [api], queryFn: () => apiFetch<ProgramDetail>(api) });
  const categories = useCategories();
  return (
    <QueryView query={program} fresh>
      {(initial) => (
        <QueryView query={categories}>
          {(items) => (
            <ProgramForm key={initial.id} initial={initial} categories={items} suspended={suspended} onCreated={() => {}} />
          )}
        </QueryView>
      )}
    </QueryView>
  );
}
