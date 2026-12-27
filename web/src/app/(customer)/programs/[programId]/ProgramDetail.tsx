'use client';

import type { components } from '@gachibook/api-types';
import {
  ApiClientError,
  BOOKING_POLICY,
  categoryOrder,
  formatDuration,
  formatPrice,
  PROGRAM_LABELS,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { EyeOff, Share2, UserRound } from 'lucide-react';
import { useState } from 'react';

import { categoryIcon } from '@/components/category/CategoryIcon';
import { Photo } from '@/components/display/Photo';
import { ErrorPanel } from '@/components/error/ErrorPanel';
import { useToast } from '@/components/feedback/Toast';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { BottomAction } from '@/components/member/BottomAction';
import { PlaceMap } from '@/components/program/PlaceMap';
import { ProgramPhotos } from '@/components/program/ProgramPhotos';
import { ScheduleList } from '@/components/program/ScheduleList';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { bookPath } from '@/lib/booking/bookings';

type Schemas = components['schemas'];
type Program = Schemas['ProgramView'];

const CATEGORIES_API = '/api/categories';

export function ProgramDetail({ programId }: { programId: string }) {
  const api = `/api/programs/${programId}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Program>(api) });
  const { error } = query;
  // 상태 코드로는 없는 프로그램과 같아 코드를 먼저 봄 (007 contracts/screens.md 3장)
  if (error instanceof ApiClientError && error.code === 'PROGRAM_UNAVAILABLE') {
    return <Unavailable categoryId={(error.details as { categoryId: number | null } | null)?.categoryId ?? null} />;
  }
  return <QueryView query={query}>{(program) => <Content program={program} />}</QueryView>;
}

function Unavailable({ categoryId }: { categoryId: number | null }) {
  return (
    <ErrorPanel
      icon={EyeOff}
      title="지금은 볼 수 없는 프로그램이에요"
      body="다른 프로그램을 찾아보세요."
      link={categoryId === null ? undefined : { href: `/programs?categoryId=${categoryId}`, label: '같은 카테고리 보기' }}
    />
  );
}

function Content({ program }: { program: Program }) {
  const { category, host, place, schedules } = program;
  const categories = useQuery({
    queryKey: [CATEGORIES_API],
    queryFn: () => apiFetch<Schemas['PublicCategoryList']>(CATEGORIES_API),
  });
  const [chosenId, setChosenId] = useState<number | null>(null);
  // 고른 뒤 다시 받은 일정이 마감됐으면 고르지 않은 것으로 봄
  const selectedId = schedules.find(({ id, status }) => id === chosenId && status === 'OPEN')?.id ?? null;
  const duration = formatDuration(program.durationMinutes);

  return (
    <>
      <ScreenHeader action={<ShareButton programId={program.id} />} />
      <div className="flex flex-col gap-8 max-md:pb-20 lg:grid lg:grid-cols-[minmax(0,1fr)_360px] lg:grid-rows-[auto_1fr] lg:gap-x-10">
        <div className="flex min-w-0 flex-col gap-6">
          <div className="-mx-4 max-md:-mt-4 md:mx-0">
            <ProgramPhotos
              title={program.title}
              photos={program.images}
              categoryOrder={categoryOrder(categories.data?.items, category.id)}
              icon={categoryIcon(category.icon)}
            />
          </div>
          <div className="flex flex-col gap-2">
            <ul className="flex flex-wrap gap-1.5">
              {[category.name, PROGRAM_LABELS.level[program.level], PROGRAM_LABELS.type[program.type]].map((name) => (
                <li key={name} className="rounded-pill bg-surface px-2 py-1 text-label">
                  {name}
                </li>
              ))}
            </ul>
            <div className="flex items-start justify-between gap-2">
              <h1 className="min-w-0 text-display break-words">{program.title}</h1>
              <div className="-my-2 -mr-3 hidden md:block">
                <ShareButton programId={program.id} />
              </div>
            </div>
            <p className="text-text-muted">{host.activityName}</p>
            <div className="lg:hidden">
              <Price value={program.price} />
            </div>
          </div>
          <dl className="grid grid-cols-[96px_minmax(0,1fr)] gap-x-3 gap-y-2.5 [&_dt]:text-text-muted">
            <dt>소요 시간</dt>
            <dd>{program.type === 'COURSE' ? `회차당 ${duration}` : duration}</dd>
            <dt>지역</dt>
            <dd>{place.regionName}</dd>
            <dt>확정 방식</dt>
            <dd>{BOOKING_POLICY.confirm[program.confirmMode]}</dd>
          </dl>
        </div>

        <div className="min-w-0 lg:row-span-2">
          <div className="flex flex-col gap-4 lg:rounded-card lg:border lg:border-divider lg:bg-card lg:p-6 lg:shadow-card">
            <div className="hidden lg:block">
              <Price value={program.price} />
            </div>
            <h2 className="text-title">일정 선택</h2>
            <ScheduleList schedules={schedules} selectedId={selectedId} onSelect={setChosenId} />
            <p className="text-caption text-text-muted">{BOOKING_POLICY.payment}</p>
            <BottomAction ownSpace>
              <ButtonLink
                href={selectedId === null ? '#' : bookPath(program.id, selectedId)}
                variant="primary"
                disabled={selectedId === null}
              >
                예약하기
              </ButtonLink>
            </BottomAction>
          </div>
        </div>

        <div className="flex min-w-0 flex-col gap-8">
          <Section title="소개">
            <LongText>{program.intro}</LongText>
          </Section>
          {program.inclusions && (
            <Section title="포함 사항">
              <LongText>{program.inclusions}</LongText>
            </Section>
          )}
          {program.materials && (
            <Section title="준비물">
              <LongText>{program.materials}</LongText>
            </Section>
          )}
          <Section title="장소">
            <PlaceMap roadAddress={place.roadAddress} detailAddress={place.detailAddress} />
          </Section>
          <Section title="호스트">
            <div className="flex items-center gap-3">
              <Photo
                src={host.profileImageUrl}
                alt={`${host.activityName} 프로필 사진`}
                icon={UserRound}
                className="size-12 shrink-0 rounded-pill"
              />
              <p className="min-w-0 font-bold break-words">{host.activityName}</p>
            </div>
            <LongText>{host.intro}</LongText>
          </Section>
          <Section title="취소 규정">
            <ul className="flex list-disc flex-col gap-1 pl-5">
              {BOOKING_POLICY.cancel.map((rule) => (
                <li key={rule}>{rule}</li>
              ))}
            </ul>
          </Section>
        </div>
      </div>
    </>
  );
}

function Price({ value }: { value: number }) {
  return (
    <p className="text-title tabular-nums">
      {formatPrice(value)} <span className="text-caption text-text-muted">1인</span>
    </p>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-3">
      <h2 className="text-title">{title}</h2>
      {children}
    </section>
  );
}

/** 호스트가 줄을 바꿔 쓴 그대로 보인다 */
const LongText = ({ children }: { children: string }) => <p className="break-words whitespace-pre-line">{children}</p>;

/** 웹의 상세 주소를 복사한다 (007 research R12) */
function ShareButton({ programId }: { programId: number }) {
  const toast = useToast();
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(`${window.location.origin}/programs/${programId}`);
      toast.success('링크를 복사했어요.');
    } catch {
      // PC의 IP로 연 개발 화면처럼 https가 아니면 클립보드를 쓸 수 없음
      toast.error('링크를 복사하지 못했어요. 주소창의 주소를 복사해 주세요.');
    }
  };
  return (
    <button
      type="button"
      aria-label="링크 복사"
      onClick={() => void copy()}
      className="flex size-12 items-center justify-center"
    >
      <Share2 aria-hidden className="size-6" />
    </button>
  );
}
