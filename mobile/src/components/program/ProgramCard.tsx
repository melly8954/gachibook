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
};

/** 프로그램 카드. 홈과 목록이 함께 쓴다 (007 "프로그램 카드") */
export function ProgramCard({ program, categoryOrder }: ProgramCardProps) {
  const router = useRouter();
  const { category, schedule, otherScheduleCount } = program;
  return (
    <Pressable
      accessibilityRole="link"
      onPress={() => router.push({ pathname: '/programs/[programId]', params: { programId: program.id } })}
      className="overflow-hidden rounded-card border border-divider bg-card"
    >
      <Photo
        src={program.coverImageUrl}
        alt="대표 사진"
        categoryOrder={categoryOrder}
        icon={categoryIcon(category.icon)}
        className="h-[150px] w-full"
      />
      {program.badges.length > 0 && (
        <View className="absolute left-3 top-3 flex-row flex-wrap gap-1">
          {program.badges.map((badge) => (
            <StatusBadge key={badge} tone={BADGE_TONES[badge]} label={STATUS_LABELS.scheduleBadge[badge]} />
          ))}
        </View>
      )}
      <View className="gap-1 px-4 pb-4 pt-3">
        <AppText variant="caption" tone="muted">{`${category.name} · ${program.regionName}`}</AppText>
        <AppText variant="subtitle">{program.title}</AppText>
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
