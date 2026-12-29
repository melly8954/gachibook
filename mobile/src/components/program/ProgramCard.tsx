import type { components } from '@gachibook/api-types';
import { formatDateTime, formatDuration, formatPrice, PROGRAM_LABELS, STATUS_LABELS } from '@gachibook/shared';
import { useRouter } from 'expo-router';
import { Pressable, View } from 'react-native';

import { categoryIcon } from '@/components/category/CategoryIcon';
import { Photo } from '@/components/display/Photo';
import { StatusBadge } from '@/components/display/StatusBadge';
import { AppText } from '@/components/ui/AppText';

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
  /** 홈의 모양. `narrow`는 2열인 추천, `row`는 곧 열리는 프로그램의 가로 카드다 (ui-design 8장 "카드") */
  layout?: 'narrow' | 'row';
};

/** 프로그램 카드. 홈과 목록이 함께 쓴다 (007 "프로그램 카드") */
export function ProgramCard({ program, categoryOrder, layout }: ProgramCardProps) {
  const router = useRouter();
  const { category, schedule, otherScheduleCount } = program;
  const isRow = layout === 'row';
  const isNarrow = layout === 'narrow';
  const badges = program.badges.length > 0 && (
    <View className={`flex-row flex-wrap gap-1 ${isRow ? '' : `absolute ${isNarrow ? 'left-2 top-2' : 'left-3 top-3'}`}`}>
      {program.badges.map((badge) => (
        <StatusBadge key={badge} tone={BADGE_TONES[badge]} label={STATUS_LABELS.scheduleBadge[badge]} />
      ))}
    </View>
  );
  return (
    <Pressable
      accessibilityRole="link"
      onPress={() => router.push({ pathname: '/programs/[programId]', params: { programId: program.id } })}
      // 2열에서 옆 카드의 제목이 두 줄이어도 높이가 같게 늘어남
      className={`overflow-hidden rounded-card border border-divider bg-card ${isRow ? 'flex-row gap-3 p-3' : 'grow'}`}
    >
      <Photo
        src={program.coverImageUrl}
        alt="대표 사진"
        categoryOrder={categoryOrder}
        icon={categoryIcon(category.icon)}
        className={isRow ? 'size-24 rounded-control' : `w-full ${isNarrow ? 'h-[110px]' : 'h-[150px]'}`}
      />
      {!isRow && badges}
      <View className={`gap-1 ${isRow ? 'flex-1' : isNarrow ? 'p-3' : 'px-4 pb-4 pt-3'}`}>
        {isRow && badges}
        <AppText variant="caption" tone="muted">{`${category.name} · ${program.regionName}`}</AppText>
        <AppText variant="subtitle" numberOfLines={isNarrow ? 2 : undefined}>
          {program.title}
        </AppText>
        <AppText variant="caption" bold numberOfLines={1}>
          {program.hostActivityName}
        </AppText>
        <AppText variant="caption" tone="muted">
          {`${PROGRAM_LABELS.level[program.level]} · ${formatDuration(program.durationMinutes)}`}
        </AppText>
        <AppText variant="caption" tone="muted">
          {`${formatDateTime(schedule.firstStartAt)}${otherScheduleCount > 0 ? ` 외 ${otherScheduleCount}개` : ''}`}
        </AppText>
        <AppText bold>{formatPrice(program.price)}</AppText>
      </View>
    </Pressable>
  );
}
