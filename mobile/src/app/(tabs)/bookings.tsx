import type { components } from '@gachibook/api-types';
import { formatDateTime } from '@gachibook/shared';
import { useInfiniteQuery } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import CalendarDays from 'lucide-react-native/icons/calendar-days';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { BookingBadge, DeletedProgramBadge } from '@/components/booking/BookingBadge';
import { Photo } from '@/components/display/Photo';
import { Screen } from '@/components/layout/Screen';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { Tabs } from '@/components/list/Tabs';
import { MemberOnly } from '@/components/member/MemberOnly';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { bookingPath, BOOKINGS_API } from '@/lib/booking/bookings';

type Booking = components['schemas']['MyBookingItem'];

const TABS = { UPCOMING: '예정', PAST: '지난', CLOSED: '취소·거절' };
type Tab = keyof typeof TABS;

const EMPTY: Record<Tab, string> = {
  UPCOMING: '예정된 예약이 없어요',
  PAST: '지난 예약이 없어요',
  CLOSED: '취소되거나 거절된 예약이 없어요',
};

/** C-05 내 예약 목록 (008 FR-011) */
export default function BookingsScreen() {
  return (
    <Screen tab title="내 예약" scroll={false}>
      <MemberOnly padded>{() => <Bookings />}</MemberOnly>
    </Screen>
  );
}

function Bookings() {
  const router = useRouter();
  const [tab, setTab] = useState<Tab>('UPCOMING');
  const query = useInfiniteQuery({
    queryKey: [BOOKINGS_API, tab],
    queryFn: ({ pageParam }) =>
      apiFetch<CursorPage<Booking>>(
        `${BOOKINGS_API}?tab=${tab}${pageParam && `&cursor=${encodeURIComponent(pageParam)}`}`,
      ),
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  return (
    <>
      <Tabs label="예약 구분" tabs={TABS} current={tab} onChange={setTab} />
      <CursorList
        // 탭을 바꾸면 맨 위에서 시작
        key={tab}
        query={query}
        itemKey={({ id }) => String(id)}
        renderItem={(booking) => <BookingCard booking={booking} />}
        empty={
          <EmptyState
            icon={CalendarDays}
            message={EMPTY[tab]}
            action={
              <Button variant="primary" onPress={() => router.navigate('/programs')}>
                프로그램 둘러보기
              </Button>
            }
          />
        }
      />
    </>
  );
}

function BookingCard({ booking }: { booking: Booking }) {
  const router = useRouter();
  const { coverImageUrl, firstSessionStartAt, id, people, programDeleted, programTitle, sessionCount, status } = booking;
  const more = sessionCount > 1 ? ` 외 ${sessionCount - 1}회` : '';
  return (
    <Pressable
      accessibilityRole="link"
      onPress={() => router.push(bookingPath(id))}
      className="flex-row gap-4 rounded-card border border-divider bg-card p-4"
    >
      <Photo src={coverImageUrl} alt="대표 사진" className="size-20 rounded-control" />
      <View className="flex-1 gap-1">
        <View className="flex-row flex-wrap gap-1">
          <BookingBadge status={status} />
          {programDeleted && <DeletedProgramBadge />}
        </View>
        <AppText variant="subtitle">{programTitle}</AppText>
        <AppText variant="caption" tone="muted">
          {`${formatDateTime(firstSessionStartAt)}${more} · ${people}명`}
        </AppText>
      </View>
    </Pressable>
  );
}
