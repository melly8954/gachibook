import type { components } from '@gachibook/api-types';
import {
  categoryOrder,
  formatDateTime,
  formatDuration,
  formatPrice,
  hostSummary,
  PROGRAM_LABELS,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import UserRound from 'lucide-react-native/icons/user-round';
import { Pressable, View } from 'react-native';

import { categoryIcon } from '@/components/category/CategoryIcon';
import { Photo } from '@/components/display/Photo';
import type { CursorPage } from '@/components/list/CursorList';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';

type Schemas = components['schemas'];

const OTHER_COUNT = 4;
const CATEGORIES_API = '/api/categories';
/** 공간 사진의 비율. 수에 맞춰 한 줄을 채운다 (ui-design 8장 "호스트 영역") */
const RATIOS = [5 / 2, 3 / 2, 4 / 3];

type HostSectionProps = {
  host: Schemas['GuestHost'];
  /** 보고 있는 프로그램. 다른 프로그램에서 뺀다 */
  programId: number;
};

/** 호스트 소개와 그 호스트의 다른 프로그램. 불러오지 못하면 소개만 보인다 (007 C-03, 008 C-06) */
export function HostSection({ host, programId }: HostSectionProps) {
  const router = useRouter();
  const { activityName, spaceImageUrls } = host;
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
    <View className="gap-6">
      <View className="gap-4 rounded-card bg-surface p-4">
        <View className="flex-row items-center gap-4">
          <Photo
            src={host.profileImageUrl}
            alt={`${activityName} 프로필 사진`}
            icon={UserRound}
            className="size-[72px] rounded-pill"
          />
          <View className="flex-1">
            <AppText variant="subtitle">{activityName}</AppText>
            <AppText variant="caption" tone="muted">
              {hostSummary(host.activeSince, total)}
            </AppText>
          </View>
        </View>
        <AppText>{host.intro}</AppText>
        {spaceImageUrls.length > 0 && (
          <View className="flex-row gap-2">
            {spaceImageUrls.map((url, index) => (
              <View key={url} className="flex-1" style={{ aspectRatio: RATIOS[spaceImageUrls.length - 1] }}>
                <Photo src={url} alt={`${activityName} 공간 사진 ${index + 1}`} className="size-full rounded-control" />
              </View>
            ))}
          </View>
        )}
        {total > 0 && (
          <Button onPress={() => router.dismissTo({ pathname: '/programs', params: { hostId: host.id } })}>
            프로그램 모두 보기
          </Button>
        )}
      </View>
      {others.length > 0 && (
        <View className="gap-3">
          <AppText accessibilityRole="header" variant="subtitle">
            이 호스트의 다른 프로그램
          </AppText>
          {others.map((program) => (
            <SmallCard key={program.id} program={program} order={categoryOrder(categories.data?.items, program.category.id)} />
          ))}
        </View>
      )}
    </View>
  );
}

function SmallCard({ program, order }: { program: Schemas['ProgramCard']; order: number }) {
  const router = useRouter();
  return (
    <Pressable
      accessibilityRole="link"
      onPress={() => router.push({ pathname: '/programs/[programId]', params: { programId: program.id } })}
      className="flex-row gap-3 rounded-card border border-divider bg-card p-3"
    >
      <Photo
        src={program.coverImageUrl}
        alt="대표 사진"
        categoryOrder={order}
        icon={categoryIcon(program.category.icon)}
        className="size-[88px] rounded-control"
      />
      <View className="flex-1 gap-0.5">
        <AppText bold numberOfLines={1}>
          {program.title}
        </AppText>
        <AppText variant="caption" tone="muted">
          {`${PROGRAM_LABELS.level[program.level]} · ${formatDuration(program.durationMinutes)}`}
        </AppText>
        <AppText variant="caption" tone="muted">
          {formatDateTime(program.schedule.firstStartAt)}
        </AppText>
        <AppText bold>{formatPrice(program.price)}</AppText>
      </View>
    </Pressable>
  );
}
