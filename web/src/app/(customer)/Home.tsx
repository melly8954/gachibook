'use client';

import type { components } from '@gachibook/api-types';
import { categoryOrder } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { CalendarX } from 'lucide-react';
import Link from 'next/link';
import { useId } from 'react';

import { BannerCarousel } from '@/components/home/BannerCarousel';
import { CategoryGrid } from '@/components/home/CategoryGrid';
import { EmptyState } from '@/components/list/EmptyState';
import { QueryView } from '@/components/list/QueryView';
import { ProgramCard } from '@/components/program/ProgramCard';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';

type Schemas = components['schemas'];

const HOME_API = '/api/home';
const CATEGORIES_API = '/api/categories';

/** C-01 홈의 내용 (010 FR-004) */
export function Home() {
  // 010 SC-001: 다른 탭이나 앱에서 돌아올 때도 다시 받음. 누구나 보는 내용이라 접근 기록이 쌓이지 않음
  const query = useQuery({
    queryKey: [HOME_API],
    queryFn: () => apiFetch<Schemas['Home']>(HOME_API),
    refetchOnWindowFocus: true,
  });
  const categories = useQuery({
    queryKey: [CATEGORIES_API],
    queryFn: () => apiFetch<Schemas['PublicCategoryList']>(CATEGORIES_API),
    refetchOnWindowFocus: true,
  });
  const orderOf = (program: Schemas['ProgramCard']) => categoryOrder(categories.data?.items, program.category.id);

  return (
    <QueryView query={query}>
      {({ banners, recommendedPrograms, upcomingPrograms }) => (
        <div className="flex flex-col gap-8 md:gap-12">
          <div className={banners.length > 0 ? 'grid gap-8 md:grid-cols-2 md:gap-10' : ''}>
            {banners.length > 0 && (
              <div className="min-w-0">
                <BannerCarousel banners={banners} />
              </div>
            )}
            {categories.data?.items.length !== 0 && (
              <Section title="카테고리">
                <QueryView query={categories} section>{({ items }) => <CategoryGrid categories={items} />}</QueryView>
              </Section>
            )}
          </div>
          {recommendedPrograms.length > 0 && (
            <Section title="추천 프로그램">
              <ul className="grid grid-cols-2 gap-3 md:gap-6">
                {recommendedPrograms.map((program) => (
                  <li key={program.id} className="min-w-0">
                    <ProgramCard program={program} categoryOrder={orderOf(program)} layout="narrow" />
                  </li>
                ))}
              </ul>
            </Section>
          )}
          <Section
            title="곧 열리는 프로그램"
            action={
              upcomingPrograms.length > 0 && (
                <Link href="/programs?bookableOnly=true" className="-my-3 py-3 text-caption font-bold! text-primary">
                  전체 보기
                </Link>
              )
            }
          >
            {upcomingPrograms.length > 0 ? (
              <ul className="flex flex-col gap-3">
                {upcomingPrograms.map((program) => (
                  <li key={program.id}>
                    <ProgramCard program={program} categoryOrder={orderOf(program)} layout="row" />
                  </li>
                ))}
              </ul>
            ) : (
              <EmptyState
                icon={CalendarX}
                message="지금 신청할 수 있는 프로그램이 없어요"
                action={<ButtonLink href="/programs">프로그램 둘러보기</ButtonLink>}
              />
            )}
          </Section>
        </div>
      )}
    </QueryView>
  );
}

type SectionProps = { title: string; action?: React.ReactNode; children: React.ReactNode };

function Section({ title, action, children }: SectionProps) {
  const id = useId();
  return (
    <section aria-labelledby={id} className="min-w-0">
      <div className="mb-4 flex items-center justify-between gap-3">
        <h2 id={id} className="text-title">
          {title}
        </h2>
        {action}
      </div>
      {children}
    </section>
  );
}
