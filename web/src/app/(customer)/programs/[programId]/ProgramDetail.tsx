'use client';

import type { components } from '@gachibook/api-types';
import {
  ApiClientError,
  BOOKING_POLICY,
  categoryOrder,
  estimatedAmount,
  formatDateTime,
  formatDuration,
  formatPrice,
  PROGRAM_LABELS,
  sessionSummary,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { ChevronDown, ChevronRight, EyeOff, UserRound } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useRef, useState } from 'react';

import { categoryIcon } from '@/components/category/CategoryIcon';
import { Photo } from '@/components/display/Photo';
import { ErrorPanel } from '@/components/error/ErrorPanel';
import { PeopleStepper } from '@/components/form/PeopleStepper';
import { DetailSection, DetailTop } from '@/components/layout/DetailSection';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { BottomAction } from '@/components/member/BottomAction';
import { HostSection } from '@/components/program/HostSection';
import { PlaceMap } from '@/components/program/PlaceMap';
import { ProgramPhotos } from '@/components/program/ProgramPhotos';
import { ScheduleList } from '@/components/program/ScheduleList';
import { SessionDates } from '@/components/program/SessionDates';
import { ShareButton } from '@/components/program/ShareButton';
import { Button, ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { bookPath } from '@/lib/booking/bookings';

type Schemas = components['schemas'];
type Program = Schemas['ProgramView'];

const CATEGORIES_API = '/api/categories';
/** C-02 */
const PROGRAMS_PATH = '/programs';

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

/**
 * 고정한 상단 메뉴 위로 올라간 것만 벗어난 것으로 본다. 화면 아래쪽까지 벗어난 것으로 보면,
 * 아래에서 위로 한 번에 지나갈 때 바뀐 것이 없어 알림이 오지 않는다.
 */
const ABOVE_ONLY = { rootMargin: '-64px 0px 100000px 0px' };

/** 고정한 상단 메뉴에 가리지 않게 옮기고, 화면 낭독기도 그 자리부터 읽게 한다 */
function goTo(element: HTMLElement | null) {
  element?.scrollIntoView({ behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
  element?.focus({ preventScroll: true });
}

function Content({ program }: { program: Program }) {
  const { category, host, place, price, schedules } = program;
  const categories = useQuery({
    queryKey: [CATEGORIES_API],
    queryFn: () => apiFetch<Schemas['PublicCategoryList']>(CATEGORIES_API),
  });
  const [chosenId, setChosenId] = useState<number | null>(null);
  const [chosenPeople, setChosenPeople] = useState(1);
  const hostBox = useRef<HTMLDivElement>(null);
  const choosing = useRef<HTMLHeadingElement>(null);
  // 고른 뒤 다시 받은 일정이 마감됐으면 고르지 않은 것으로 봄
  const selected = schedules.find(({ id, status }) => id === chosenId && status === 'OPEN') ?? null;
  const maxPeople = selected ? Math.max(Math.min(program.maxPartySize, selected.remainingSeats), 1) : 1;
  const people = Math.min(chosenPeople, maxPeople);
  const amount = formatPrice(estimatedAmount(price, people));
  const duration = formatDuration(program.durationMinutes);
  const chips = [
    [`categoryId=${category.id}`, category.name],
    [`level=${program.level}`, PROGRAM_LABELS.level[program.level]],
    [`type=${program.type}`, PROGRAM_LABELS.type[program.type]],
  ];
  const bookButton = (
    <ButtonLink
      href={selected === null ? '#' : bookPath(program.id, selected.id, people)}
      variant="primary"
      disabled={selected === null}
    >
      예약하기
    </ButtonLink>
  );

  return (
    <div className="max-md:pb-20">
      <ScreenHeader
        parent={{ href: PROGRAMS_PATH, label: '프로그램' }}
        action={<ShareButton programId={program.id} title={program.title} iconOnly />}
      />
      <DetailTop
        photo={
          <ProgramPhotos
            title={program.title}
            photos={program.images}
            categoryOrder={categoryOrder(categories.data?.items, category.id)}
            icon={categoryIcon(category.icon)}
          />
        }
      >
        <div className="flex flex-col gap-2">
          <ul className="flex flex-wrap gap-2">
            {chips.map(([condition, name]) => (
              <li key={condition}>
                <Link
                  href={`${PROGRAMS_PATH}?${condition}`}
                  className="flex h-9 items-center gap-0.5 rounded-pill border border-divider pr-2 pl-3 text-label"
                >
                  {name}
                  <ChevronRight aria-hidden className="size-4" />
                </Link>
              </li>
            ))}
          </ul>
          <div className="flex items-start justify-between gap-4">
            <h1 className="min-w-0 pt-1 text-display break-words">{program.title}</h1>
            <div className="shrink-0 max-md:hidden">
              <ShareButton programId={program.id} title={program.title} />
            </div>
          </div>
          <button
            type="button"
            onClick={() => goTo(hostBox.current)}
            className="flex min-h-11 max-w-full items-center gap-2 self-start font-bold"
          >
            <Photo src={host.profileImageUrl} alt="" icon={UserRound} className="size-7 shrink-0 rounded-pill" />
            <span className="min-w-0 truncate">{host.activityName}</span>
            <ChevronDown aria-hidden className="size-4 shrink-0" />
          </button>
        </div>
        <div className="flex flex-col gap-2">
          <div className="flex items-baseline justify-between gap-2">
            <h2 ref={choosing} tabIndex={-1} className="scroll-mt-20 text-subtitle outline-none">
              일정 선택
            </h2>
            {schedules.length > 0 && (
              <span className="text-caption text-text-muted tabular-nums">{`${schedules.length}개`}</span>
            )}
          </div>
          <ScheduleList schedules={schedules} selectedId={selected?.id ?? null} onSelect={setChosenId} />
        </div>
        {schedules.length > 0 && <PeopleStepper value={people} max={maxPeople} onChange={setChosenPeople} />}
        <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 border-t border-divider pt-4">
          <div>
            <p>예상 금액</p>
            <p className="text-caption text-text-muted tabular-nums">
              {price === 0 ? '1인 무료' : `1인 ${formatPrice(price)} · 현장에서 결제`}
            </p>
          </div>
          <strong className="ml-auto text-display tabular-nums" aria-live="polite">
            {amount}
          </strong>
        </div>
        <BottomAction ownSpace>{bookButton}</BottomAction>
        {schedules.length > 0 && (
          <BookingBar
            schedule={selected && [formatDateTime(selected.sessions[0]), sessionSummary(selected.sessions)]}
            people={people}
            amount={amount}
          >
            {selected ? (
              bookButton
            ) : (
              <Button variant="primary" onClick={() => goTo(choosing.current)}>
                일정 고르기
              </Button>
            )}
          </BookingBar>
        )}
      </DetailTop>

      <div className="mt-2">
        <DetailSection title="소개">
          <LongText>{program.intro}</LongText>
        </DetailSection>
        {selected && selected.sessions.length > 1 && (
          <DetailSection title="회차 날짜">
            <SessionDates startAts={selected.sessions} />
          </DetailSection>
        )}
        <DetailSection title="진행 정보">
          <dl className="grid grid-cols-[96px_minmax(0,1fr)] gap-x-3 gap-y-2.5 [&_dt]:text-text-muted">
            <dt>소요 시간</dt>
            <dd>{program.type === 'COURSE' ? `회차당 ${duration}` : duration}</dd>
            <dt>지역</dt>
            <dd>{place.regionName}</dd>
            <dt>확정 방식</dt>
            <dd>{BOOKING_POLICY.confirm[program.confirmMode]}</dd>
          </dl>
        </DetailSection>
        {program.inclusions && (
          <DetailSection title="포함 사항">
            <LongText>{program.inclusions}</LongText>
          </DetailSection>
        )}
        {program.materials && (
          <DetailSection title="준비물">
            <LongText>{program.materials}</LongText>
          </DetailSection>
        )}
        <DetailSection title="장소">
          <PlaceMap roadAddress={place.roadAddress} detailAddress={place.detailAddress} />
        </DetailSection>
        <DetailSection title="호스트">
          <div ref={hostBox} tabIndex={-1} className="scroll-mt-28 outline-none">
            <HostSection host={host} programId={program.id} categories={categories.data?.items} />
          </div>
        </DetailSection>
        <DetailSection title="취소 규정">
          <ul className="flex list-disc flex-col gap-1 pl-5">
            {BOOKING_POLICY.cancel.map((rule) => (
              <li key={rule}>{rule}</li>
            ))}
          </ul>
        </DetailSection>
      </div>
    </div>
  );
}

type BookingBarProps = {
  /** 고른 일정의 일시와 과정형 요약. 고르지 않았으면 null */
  schedule: [string, string | null] | null;
  people: number;
  amount: string;
  /** 오른쪽 끝의 버튼 */
  children: React.ReactNode;
};

/** 넓은 화면에서 카드가 화면 위로 벗어나면 아래에 고정하는 예약 줄 (ui-design 8장) */
function BookingBar({ schedule, people, amount, children }: BookingBarProps) {
  const mark = useRef<HTMLDivElement>(null);
  const [shown, setShown] = useState(false);
  useEffect(() => {
    const observer = new IntersectionObserver(([entry]) => setShown(!entry.isIntersecting), ABOVE_ONLY);
    observer.observe(mark.current!);
    return () => observer.disconnect();
  }, []);
  return (
    <>
      {/* 카드의 맨 아래. 여기가 위로 벗어나면 카드의 예약하기도 보이지 않음 */}
      <div ref={mark} aria-hidden className="-mt-5 h-px" />
      {shown && (
        <div
          data-bottom-bar
          role="region"
          aria-label="예약"
          className="fixed inset-x-0 bottom-0 z-20 border-t border-divider bg-background shadow-floating max-md:hidden"
        >
          <div className="mx-auto flex h-18 max-w-[1248px] items-center gap-6 px-6">
            <div className="min-w-0 flex-1">
              <p className="truncate font-bold">{schedule ? schedule[0] : '일정을 골라 주세요'}</p>
              {schedule && (
                <p className="truncate text-caption text-text-muted">
                  {[schedule[1], `${people}명`].filter(Boolean).join(' · ')}
                </p>
              )}
            </div>
            {schedule && <strong className="text-title tabular-nums">{amount}</strong>}
            <div className="flex w-50 flex-col">{children}</div>
          </div>
        </div>
      )}
    </>
  );
}

/** 호스트가 줄을 바꿔 쓴 그대로 보인다 */
const LongText = ({ children }: { children: string }) => <p className="break-words whitespace-pre-line">{children}</p>;
