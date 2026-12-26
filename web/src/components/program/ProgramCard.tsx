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
};

/** 프로그램 카드. 홈과 목록이 함께 쓴다 (007 "프로그램 카드") */
export function ProgramCard({ program, categoryOrder }: ProgramCardProps) {
  const { category, schedule, otherScheduleCount } = program;
  return (
    <Link
      href={`/programs/${program.id}`}
      className="relative block h-full overflow-hidden rounded-card border border-divider bg-card shadow-card"
    >
      <Photo
        src={program.coverImageUrl}
        alt="대표 사진"
        categoryOrder={categoryOrder}
        icon={categoryIcon(category.icon)}
        className="h-[150px] w-full md:h-[220px]"
        lazy
      />
      {program.badges.length > 0 && (
        <div className="absolute top-3 left-3 flex flex-wrap gap-1">
          {program.badges.map((badge) => (
            <StatusBadge key={badge} tone={BADGE_TONES[badge]} label={STATUS_LABELS.scheduleBadge[badge]} />
          ))}
        </div>
      )}
      <div className="flex flex-col gap-1 px-4 pt-3 pb-4">
        <p className="text-caption text-text-muted">{`${category.name} · ${program.regionName}`}</p>
        <h2 className="text-subtitle break-words">{program.title}</h2>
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
