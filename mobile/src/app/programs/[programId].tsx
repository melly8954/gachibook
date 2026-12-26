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
import { useLocalSearchParams, useRouter } from 'expo-router';
import EyeOff from 'lucide-react-native/icons/eye-off';
import Share2 from 'lucide-react-native/icons/share-2';
import UserRound from 'lucide-react-native/icons/user-round';
import { useState } from 'react';
import { Pressable, ScrollView, Share, View, type ViewProps } from 'react-native';

import { categoryIcon } from '@/components/category/CategoryIcon';
import { Photo } from '@/components/display/Photo';
import { ErrorPanel } from '@/components/error/ErrorPanel';
import { NotFound } from '@/components/error/NotFound';
import { useToast } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { QueryView } from '@/components/list/QueryView';
import { PlaceMap } from '@/components/program/PlaceMap';
import { ProgramPhotos } from '@/components/program/ProgramPhotos';
import { ScheduleList } from '@/components/program/ScheduleList';
import { AppText } from '@/components/ui/AppText';
import { apiFetch } from '@/lib/api/client';
import { config } from '@/lib/config';
import { useSeen } from '@/lib/list/useSeen';
import { useColors } from '@/lib/theme/useColors';

type Schemas = components['schemas'];
type Program = Schemas['ProgramView'];

const CATEGORIES_API = '/api/categories';

/** C-03 프로그램 상세 (007 FR-001~FR-003) */
export default function ProgramScreen() {
  const { programId } = useLocalSearchParams<{ programId: string }>();
  // 서버가 읽을 수 있는 번호만 받음
  if (!/^[1-9]\d{0,17}$/.test(programId)) {
    return (
      <Screen>
        <NotFound />
      </Screen>
    );
  }
  return <ProgramDetail key={programId} programId={programId} />;
}

function ProgramDetail({ programId }: { programId: string }) {
  const api = `/api/programs/${programId}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Program>(api) });
  const { seen, scrollProps, onTargetLayout } = useSeen();
  const { error } = query;
  // 상태 코드로는 없는 프로그램과 같아 코드를 먼저 봄 (007 contracts/screens.md 3장)
  if (error instanceof ApiClientError && error.code === 'PROGRAM_UNAVAILABLE') {
    return <Unavailable categoryId={(error.details as { categoryId: number | null } | null)?.categoryId ?? null} />;
  }
  return (
    <Screen scroll={false} action={query.data && <ShareButton program={query.data} />}>
      <ScrollView {...scrollProps} contentContainerClassName="grow p-4">
        <QueryView query={query}>
          {(program) => <Content program={program} mapSeen={seen} onMapLayout={onTargetLayout} />}
        </QueryView>
      </ScrollView>
    </Screen>
  );
}

function Unavailable({ categoryId }: { categoryId: number | null }) {
  const router = useRouter();
  return (
    <Screen>
      <ErrorPanel
        icon={EyeOff}
        title="지금은 볼 수 없는 프로그램이에요"
        body="다른 프로그램을 찾아보세요."
        link={
          categoryId === null
            ? undefined
            : {
                label: '같은 카테고리 보기',
                onPress: () => router.dismissTo({ pathname: '/programs', params: { categoryId } }),
              }
        }
      />
    </Screen>
  );
}

type ContentProps = { program: Program; mapSeen: boolean; onMapLayout: ViewProps['onLayout'] };

function Content({ program, mapSeen, onMapLayout }: ContentProps) {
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
    <View className="gap-8">
      <View className="gap-6">
        <View className="-mx-4 -mt-4">
          <ProgramPhotos
            title={program.title}
            photos={program.images}
            categoryOrder={categoryOrder(categories.data?.items, category.id)}
            icon={categoryIcon(category.icon)}
          />
        </View>
        <View className="gap-2">
          <View className="flex-row flex-wrap gap-1.5">
            {[category.name, PROGRAM_LABELS.level[program.level], PROGRAM_LABELS.type[program.type]].map((name) => (
              <View key={name} className="rounded-pill bg-surface px-2 py-1">
                <AppText variant="label">{name}</AppText>
              </View>
            ))}
          </View>
          <AppText accessibilityRole="header" variant="display">
            {program.title}
          </AppText>
          <AppText tone="muted">{host.activityName}</AppText>
          <AppText variant="title">
            {`${formatPrice(program.price)} `}
            <AppText variant="caption" tone="muted">
              1인
            </AppText>
          </AppText>
        </View>
        <View className="gap-2.5">
          <Info name="소요 시간">{program.type === 'COURSE' ? `회차당 ${duration}` : duration}</Info>
          <Info name="지역">{place.regionName}</Info>
          <Info name="확정 방식">{BOOKING_POLICY.confirm[program.confirmMode]}</Info>
        </View>
      </View>
      <Section title="일정 선택">
        <ScheduleList schedules={schedules} selectedId={selectedId} onSelect={setChosenId} />
        <AppText variant="caption" tone="muted">
          {BOOKING_POLICY.payment}
        </AppText>
      </Section>
      <Section title="소개">
        <AppText>{program.intro}</AppText>
      </Section>
      {program.inclusions && (
        <Section title="포함 사항">
          <AppText>{program.inclusions}</AppText>
        </Section>
      )}
      {program.materials && (
        <Section title="준비물">
          <AppText>{program.materials}</AppText>
        </Section>
      )}
      <Section title="장소" onLayout={onMapLayout}>
        <PlaceMap roadAddress={place.roadAddress} detailAddress={place.detailAddress} seen={mapSeen} />
      </Section>
      <Section title="호스트">
        <View className="flex-row items-center gap-3">
          <Photo
            src={host.profileImageUrl}
            alt={`${host.activityName} 프로필 사진`}
            icon={UserRound}
            className="size-12 rounded-pill"
          />
          <AppText bold className="flex-1">
            {host.activityName}
          </AppText>
        </View>
        <AppText>{host.intro}</AppText>
      </Section>
      <Section title="취소 규정">
        {BOOKING_POLICY.cancel.map((rule) => (
          <View key={rule} className="flex-row gap-2">
            <AppText>•</AppText>
            <AppText className="flex-1">{rule}</AppText>
          </View>
        ))}
      </Section>
    </View>
  );
}

function Info({ name, children }: { name: string; children: string }) {
  return (
    <View className="flex-row gap-3">
      <AppText tone="muted" className="w-24">
        {name}
      </AppText>
      <AppText className="flex-1">{children}</AppText>
    </View>
  );
}

function Section({ title, onLayout, children }: Pick<ViewProps, 'onLayout' | 'children'> & { title: string }) {
  return (
    <View onLayout={onLayout} className="gap-3">
      <AppText accessibilityRole="header" variant="title">
        {title}
      </AppText>
      {children}
    </View>
  );
}

/** 웹의 상세 주소를 기기 공유 창으로 보낸다 (007 research R12) */
function ShareButton({ program }: { program: Program }) {
  const colors = useColors();
  const toast = useToast();
  const share = () =>
    Share.share({ title: program.title, message: `${config.webUrl}/programs/${program.id}` }).catch(() =>
      toast.error('공유 창을 열지 못했어요. 다시 시도해 주세요.'),
    );
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel="공유"
      onPress={() => void share()}
      className="size-12 items-center justify-center"
    >
      <Share2 color={colors.text} size={24} />
    </Pressable>
  );
}
