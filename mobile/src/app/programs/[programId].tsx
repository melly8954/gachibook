import type { components } from '@gachibook/api-types';
import {
  ApiClientError,
  BOOKING_POLICY,
  categoryOrder,
  estimatedAmount,
  formatDuration,
  formatPrice,
  PROGRAM_LABELS,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useLocalSearchParams, useRouter } from 'expo-router';
import ChevronDown from 'lucide-react-native/icons/chevron-down';
import EyeOff from 'lucide-react-native/icons/eye-off';
import Share2 from 'lucide-react-native/icons/share-2';
import { useRef, useState } from 'react';
import { Pressable, ScrollView, type ScrollViewInstance, Share, View, type ViewProps } from 'react-native';

import { categoryIcon } from '@/components/category/CategoryIcon';
import { ErrorPanel } from '@/components/error/ErrorPanel';
import { NotFound } from '@/components/error/NotFound';
import { useToast } from '@/components/feedback/Toast';
import { PeopleStepper } from '@/components/form/PeopleStepper';
import { BottomBar } from '@/components/layout/BottomBar';
import { Screen } from '@/components/layout/Screen';
import { Section } from '@/components/layout/Section';
import { QueryView } from '@/components/list/QueryView';
import { HostSection } from '@/components/program/HostSection';
import { PlaceMap } from '@/components/program/PlaceMap';
import { ProgramPhotos } from '@/components/program/ProgramPhotos';
import { ScheduleList } from '@/components/program/ScheduleList';
import { SessionDates } from '@/components/program/SessionDates';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useLoginRedirect } from '@/lib/api/ApiProvider';
import { apiFetch } from '@/lib/api/client';
import { bookPath } from '@/lib/booking/bookings';
import { config } from '@/lib/config';
import { useSeen } from '@/lib/list/useSeen';
import { readTokens } from '@/lib/member/tokenStore';
import { isId } from '@/lib/route/isId';
import { useColors } from '@/lib/theme/useColors';

type Schemas = components['schemas'];
type Program = Schemas['ProgramView'];

const CATEGORIES_API = '/api/categories';

/** C-03 프로그램 상세 (007 FR-001~FR-003) */
export default function ProgramScreen() {
  const { programId } = useLocalSearchParams<{ programId: string }>();
  if (!isId(programId)) {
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
  const [chosenId, setChosenId] = useState<number | null>(null);
  // 고른 뒤 다시 받은 일정이 마감됐으면 고르지 않은 것으로 봄
  const selected = query.data?.schedules.find(({ id, status }) => id === chosenId && status === 'OPEN') ?? null;
  const [chosenPeople, setChosenPeople] = useState(1);
  const maxPeople =
    query.data && selected ? Math.max(Math.min(query.data.maxPartySize, selected.remainingSeats), 1) : 1;
  const people = Math.min(chosenPeople, maxPeople);
  const scroller = useRef<ScrollViewInstance>(null);
  const hostTop = useRef(0);
  // 상태 코드로는 없는 프로그램과 같아 코드를 먼저 봄 (007 contracts/screens.md 3장)
  if (error instanceof ApiClientError && error.code === 'PROGRAM_UNAVAILABLE') {
    return <Unavailable categoryId={(error.details as { categoryId: number | null } | null)?.categoryId ?? null} />;
  }
  return (
    <Screen scroll={false} action={query.data && <ShareButton program={query.data} />}>
      <ScrollView ref={scroller} {...scrollProps} contentContainerClassName="grow p-4">
        <QueryView query={query}>
          {(program) => (
            <Content
              program={program}
              selected={selected}
              onSelect={setChosenId}
              people={people}
              maxPeople={maxPeople}
              onPeopleChange={setChosenPeople}
              onHostPress={() => scroller.current?.scrollTo({ y: hostTop.current })}
              onHostLayout={({ nativeEvent }) => {
                hostTop.current = nativeEvent.layout.y;
              }}
              mapSeen={seen}
              onMapLayout={onTargetLayout}
            />
          )}
        </QueryView>
      </ScrollView>
      {query.data && <BookButton programId={programId} scheduleId={selected?.id ?? null} people={people} />}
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

/** 예약 신청(C-04)으로 가는 버튼. 일정을 골라야 누를 수 있다 */
type BookButtonProps = { programId: string; scheduleId: number | null; people: number };

function BookButton({ programId, scheduleId, people }: BookButtonProps) {
  const router = useRouter();
  const { openLogin } = useLoginRedirect();
  const book = async () => {
    const path = bookPath(programId, scheduleId!, String(people));
    // 001 FR-023: 로그인 전이면 이 화면 위에 로그인 화면을 열어, 로그인한 뒤에도 뒤로 가면 이 화면이 나오게 함
    if ((await readTokens()) === null) {
      openLogin(path);
    } else {
      router.push(path);
    }
  };
  return (
    <BottomBar>
      <Button variant="primary" disabled={scheduleId === null} onPress={() => void book()}>
        예약하기
      </Button>
    </BottomBar>
  );
}

type ContentProps = {
  program: Program;
  selected: Schemas['UpcomingSchedule'] | null;
  onSelect: (scheduleId: number) => void;
  people: number;
  maxPeople: number;
  onPeopleChange: (people: number) => void;
  onHostPress: () => void;
  onHostLayout: ViewProps['onLayout'];
  mapSeen: boolean;
  onMapLayout: ViewProps['onLayout'];
};

function Content({
  program,
  selected,
  onSelect,
  people,
  maxPeople,
  onPeopleChange,
  onHostPress,
  onHostLayout,
  mapSeen,
  onMapLayout,
}: ContentProps) {
  const router = useRouter();
  const colors = useColors();
  const { category, host, place, price, schedules } = program;
  const categories = useQuery({
    queryKey: [CATEGORIES_API],
    queryFn: () => apiFetch<Schemas['PublicCategoryList']>(CATEGORIES_API),
  });
  const duration = formatDuration(program.durationMinutes);
  const chips = [
    { name: category.name, params: { categoryId: category.id } },
    { name: PROGRAM_LABELS.level[program.level], params: { level: program.level } },
    { name: PROGRAM_LABELS.type[program.type], params: { type: program.type } },
  ];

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
            {chips.map(({ name, params }) => (
              <Pressable
                key={name}
                accessibilityRole="link"
                // 칸은 작게 두고 누를 수 있는 자리만 넓힘
                hitSlop={6}
                onPress={() => router.dismissTo({ pathname: '/programs', params })}
                className="min-h-9 justify-center rounded-pill border border-divider px-3"
              >
                <AppText variant="label">{name}</AppText>
              </Pressable>
            ))}
          </View>
          <AppText accessibilityRole="header" variant="display">
            {program.title}
          </AppText>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={`${host.activityName} 소개 보기`}
            onPress={onHostPress}
            className="min-h-12 flex-row items-center gap-1 self-start"
          >
            <AppText bold>{host.activityName}</AppText>
            <ChevronDown color={colors.text} size={16} />
          </Pressable>
        </View>
        <View className="gap-2.5">
          <Info name="소요 시간">{program.type === 'COURSE' ? `회차당 ${duration}` : duration}</Info>
          <Info name="지역">{place.regionName}</Info>
          <Info name="확정 방식">{BOOKING_POLICY.confirm[program.confirmMode]}</Info>
        </View>
      </View>
      <Section title="일정 선택">
        <ScheduleList schedules={schedules} selectedId={selected?.id ?? null} onSelect={onSelect} />
        {selected && selected.sessions.length > 1 && <SessionDates startAts={selected.sessions} />}
        {schedules.length > 0 && <PeopleStepper value={people} max={maxPeople} onChange={onPeopleChange} />}
        <View className="flex-row flex-wrap items-center justify-between gap-2 border-t border-divider pt-3">
          <View>
            <AppText>예상 금액</AppText>
            <AppText variant="caption" tone="muted">
              {price === 0 ? '1인 무료' : `1인 ${formatPrice(price)} · 현장에서 결제`}
            </AppText>
          </View>
          <AppText variant="title" accessibilityLiveRegion="polite">
            {formatPrice(estimatedAmount(price, people))}
          </AppText>
        </View>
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
      <Section title="호스트" onLayout={onHostLayout}>
        <HostSection host={host} programId={program.id} categories={categories.data?.items} />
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
