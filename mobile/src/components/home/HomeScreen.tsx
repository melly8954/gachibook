import type { components } from '@gachibook/api-types';
import { categoryOrder } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import CalendarX from 'lucide-react-native/icons/calendar-x';
import { Pressable, View } from 'react-native';

import { Section } from '@/components/layout/Section';
import { EmptyState } from '@/components/list/EmptyState';
import { QueryView } from '@/components/list/QueryView';
import { ProgramCard } from '@/components/program/ProgramCard';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useRefetchOnFocus } from '@/lib/list/useRefetchOnFocus';
import { useRefetchOnForeground } from '@/lib/list/useRefetchOnForeground';

import { BannerCarousel } from './BannerCarousel';
import { CategoryGrid } from './CategoryGrid';

type Schemas = components['schemas'];

const HOME_API = '/api/home';
const CATEGORIES_API = '/api/categories';

/** C-01 홈의 내용 (010 FR-004) */
export function HomeScreen() {
  const router = useRouter();
  const query = useQuery({ queryKey: [HOME_API], queryFn: () => apiFetch<Schemas['Home']>(HOME_API) });
  const categories = useQuery({
    queryKey: [CATEGORIES_API],
    queryFn: () => apiFetch<Schemas['PublicCategoryList']>(CATEGORIES_API),
  });
  useRefetchOnForeground(query);
  useRefetchOnForeground(categories);
  // 카테고리가 하나도 없어 영역을 숨긴 동안에도 다시 받음
  useRefetchOnFocus(categories);
  const orderOf = (program: Schemas['ProgramCard']) => categoryOrder(categories.data?.items, program.category.id);

  return (
    <QueryView query={query}>
      {({ banners, recommendedPrograms, upcomingPrograms }) => (
        <View className="gap-8">
          {banners.length > 0 && <BannerCarousel banners={banners} />}
          {categories.data?.items.length !== 0 && (
            <Section title="카테고리">
              <QueryView query={categories} section>
                {({ items }) => <CategoryGrid categories={items} />}
              </QueryView>
            </Section>
          )}
          {recommendedPrograms.length > 0 && (
            <Section title="추천 프로그램">
              <View className="-mx-1.5 flex-row flex-wrap gap-y-3">
                {recommendedPrograms.map((program) => (
                  <View key={program.id} className="w-1/2 px-1.5">
                    <ProgramCard program={program} categoryOrder={orderOf(program)} layout="narrow" />
                  </View>
                ))}
              </View>
            </Section>
          )}
          <Section
            title="곧 열리는 프로그램"
            action={
              upcomingPrograms.length > 0 && (
                <Pressable
                  accessibilityRole="link"
                  accessibilityLabel="전체 보기"
                  onPress={() => router.push({ pathname: '/programs', params: { bookableOnly: 'true' } })}
                  className="-my-2.5 min-h-12 justify-center"
                >
                  <AppText variant="caption" tone="primary" bold>
                    전체 보기
                  </AppText>
                </Pressable>
              )
            }
          >
            {upcomingPrograms.length > 0 ? (
              upcomingPrograms.map((program) => (
                <ProgramCard key={program.id} program={program} categoryOrder={orderOf(program)} layout="row" />
              ))
            ) : (
              <EmptyState
                icon={CalendarX}
                message="지금 신청할 수 있는 프로그램이 없어요"
                action={<Button onPress={() => router.push('/programs')}>프로그램 둘러보기</Button>}
              />
            )}
          </Section>
        </View>
      )}
    </QueryView>
  );
}
