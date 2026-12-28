import type { components } from '@gachibook/api-types';
import { formatDateTime, formatDuration, formatPrice, PROGRAM_LABELS, STATUS_LABELS } from '@gachibook/shared';
import Link from 'next/link';

import { categoryIcon } from '@/components/category/CategoryIcon';
import { Photo } from '@/components/display/Photo';
import { StatusBadge } from '@/components/display/StatusBadge';

type Program = components['schemas']['ProgramCard'];

const BADGE_TONES: Record<Program['badges'][number], 'yellow' | 'gray'> = {
  SEATS_LOW: 'yellow',
  DEADLINE_SOON: 'yellow',
  SOLD_OUT: 'gray',
  CLOSED: 'gray',
};

type ProgramCardProps = {
  program: Program;
  /** 대체 이미지의 색을 고르는 카테고리의 순서 */
  categoryOrder: number;
  /** 홈의 휴대폰 폭 모양. `narrow`는 2열인 추천, `row`는 곧 열리는 프로그램의 가로 카드다 (ui-design 8장 "카드") */
  layout?: 'narrow' | 'row';
};

/** 프로그램 카드. 홈과 목록이 함께 쓴다 (007 "프로그램 카드") */
export function ProgramCard({ program, categoryOrder, layout }: ProgramCardProps) {
  const { category, schedule, otherScheduleCount } = program;
  const isRow = layout === 'row';
  const isNarrow = layout === 'narrow';
  // 홈에서는 영역의 제목 아래에 놓임
  const Title = layout ? 'h3' : 'h2';
  const badges = program.badges.length > 0 && (
    <div className={`flex flex-wrap gap-1 ${isRow ? 'md:absolute md:top-3 md:left-3' : `absolute ${isNarrow ? 'top-2 left-2 md:top-3 md:left-3' : 'top-3 left-3'}`}`}>
      {program.badges.map((badge) => (
        <StatusBadge key={badge} tone={BADGE_TONES[badge]} label={STATUS_LABELS.scheduleBadge[badge]} />
      ))}
    </div>
  );
  return (
    <Link
      href={`/programs/${program.id}`}
      className={`relative h-full overflow-hidden rounded-card border border-divider bg-card shadow-card block ${isRow ? 'max-md:flex max-md:gap-3 max-md:p-3' : ''}`}
    >
      <Photo
        src={program.coverImageUrl}
        alt="대표 사진"
        categoryOrder={categoryOrder}
        icon={categoryIcon(category.icon)}
        className={`md:h-[220px] md:w-full min-[75rem]:h-40 ${isRow ? 'max-md:size-24 max-md:shrink-0 max-md:rounded-control' : `w-full ${isNarrow ? 'h-[110px]' : 'h-[150px]'}`}`}
        lazy
      />
      {!isRow && badges}
      <div
        className={`flex flex-col gap-1 ${isRow ? 'max-md:min-w-0 max-md:flex-1 md:px-4 md:pt-3 md:pb-4' : isNarrow ? 'p-3 md:px-4 md:pb-4' : 'px-4 pt-3 pb-4'}`}
      >
        {isRow && badges}
        <p className="text-caption text-text-muted">{`${category.name} · ${program.regionName}`}</p>
        <Title className={`text-subtitle break-words ${isNarrow ? 'line-clamp-2' : isRow ? 'md:line-clamp-2' : ''}`}>{program.title}</Title>
        <p className="truncate text-caption font-bold!">{program.hostActivityName}</p>
        <p className="text-caption text-text-muted">
          {`${PROGRAM_LABELS.level[program.level]} · ${formatDuration(program.durationMinutes)}`}
        </p>
        <p className="text-caption text-text-muted tabular-nums">
          {formatDateTime(schedule.firstStartAt)}
          {otherScheduleCount > 0 && ` 외 ${otherScheduleCount}개`}
        </p>
        <p className="font-bold tabular-nums">{formatPrice(program.price)}</p>
      </div>
    </Link>
  );
}
