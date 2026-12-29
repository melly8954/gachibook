'use client';

import type { components } from '@gachibook/api-types';
import {
  categoryOrder,
  formatDateTime,
  formatDuration,
  formatPrice,
  hostSummary,
  parseConditions,
  PROGRAM_LABELS,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';

import { categoryIcon } from '@/components/category/CategoryIcon';
import { Photo } from '@/components/display/Photo';
import { HostIntro } from '@/components/host/HostIntro';
import type { CursorPage } from '@/components/list/CursorList';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { programsUrl } from '@/lib/program/programs';

type Schemas = components['schemas'];

const OTHER_COUNT = 4;
const CATEGORIES_API = '/api/categories';

type HostSectionProps = {
  host: Schemas['GuestHost'];
  /** 보고 있는 프로그램. 다른 프로그램에서 뺀다 */
  programId: number;
};

/** 호스트 소개와 그 호스트의 다른 프로그램. 불러오지 못하면 소개만 보인다 (007 C-03, 008 C-06) */
export function HostSection({ host, programId }: HostSectionProps) {
  const api = `/api/programs?hostId=${host.id}`;
  const { data } = useQuery({
    queryKey: [api],
    queryFn: () => apiFetch<CursorPage<Schemas['ProgramCard']>>(api),
  });
  const categories = useQuery({
    queryKey: [CATEGORIES_API],
    queryFn: () => apiFetch<Schemas['PublicCategoryList']>(CATEGORIES_API),
  });
  const total = data?.totalElements ?? 0;
  const others = data?.items.filter(({ id }) => id !== programId).slice(0, OTHER_COUNT) ?? [];
  return (
    <div className="flex flex-col gap-6">
      <HostIntro
        {...host}
        summary={hostSummary(host.activeSince, total)}
        action={
          total > 0 && (
            <ButtonLink href={programsUrl({ ...parseConditions(new URLSearchParams()), hostId: host.id })}>
              프로그램 모두 보기
            </ButtonLink>
          )
        }
      />
      {others.length > 0 && (
        <section className="flex flex-col gap-3">
          <h3 className="text-subtitle">이 호스트의 다른 프로그램</h3>
          <ul className="grid grid-cols-1 gap-3 md:grid-cols-2">
            {others.map((program) => (
              <li key={program.id}>
                <SmallCard program={program} order={categoryOrder(categories.data?.items, program.category.id)} />
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}

function SmallCard({ program, order }: { program: Schemas['ProgramCard']; order: number }) {
  return (
    <Link
      href={`/programs/${program.id}`}
      className="flex h-full gap-3 rounded-card border border-divider bg-card p-3 shadow-card"
    >
      <Photo
        src={program.coverImageUrl}
        alt="대표 사진"
        categoryOrder={order}
        icon={categoryIcon(program.category.icon)}
        className="size-22 shrink-0 rounded-control"
        lazy
      />
      <div className="flex min-w-0 flex-1 flex-col gap-0.5 text-caption text-text-muted">
        <p className="truncate text-body font-bold! text-text">{program.title}</p>
        <p>{`${PROGRAM_LABELS.level[program.level]} · ${formatDuration(program.durationMinutes)}`}</p>
        <p className="tabular-nums">{formatDateTime(program.schedule.firstStartAt)}</p>
        <p className="text-body font-bold! text-text tabular-nums">{formatPrice(program.price)}</p>
      </div>
    </Link>
  );
}
