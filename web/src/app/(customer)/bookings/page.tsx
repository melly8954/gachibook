'use client';

import type { components } from '@gachibook/api-types';
import { formatDateTime } from '@gachibook/shared';
import { useInfiniteQuery } from '@tanstack/react-query';
import { CalendarDays } from 'lucide-react';
import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { Suspense } from 'react';

import { BookingBadge, DeletedProgramBadge } from '@/components/booking/BookingBadge';
import { Photo } from '@/components/display/Photo';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { Tabs } from '@/components/list/Tabs';
import { MemberOnly } from '@/components/member/MemberOnly';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { bookingPath, BOOKINGS_API, BOOKINGS_PATH } from '@/lib/booking/bookings';

type Booking = components['schemas']['MyBookingItem'];

const TABS = { upcoming: '예정', past: '지난', closed: '취소·거절' };
type Tab = keyof typeof TABS;

const EMPTY: Record<Tab, string> = {
  upcoming: '예정된 예약이 없어요',
  past: '지난 예약이 없어요',
  closed: '취소되거나 거절된 예약이 없어요',
};

/** C-05 내 예약 목록 (008 FR-011) */
export default function Page() {
  return (
    <>
      <ScreenHeader title="내 예약" />
      <MemberOnly>
        {() => (
          <Suspense>
            <Bookings />
          </Suspense>
        )}
      </MemberOnly>
    </>
  );
}

function Bookings() {
  const inAddress = useSearchParams().get('tab');
  const tab: Tab = inAddress === 'past' || inAddress === 'closed' ? inAddress : 'upcoming';
  const query = useInfiniteQuery({
    queryKey: [BOOKINGS_API, tab],
    queryFn: ({ pageParam }) =>
      apiFetch<CursorPage<Booking>>(
        `${BOOKINGS_API}?tab=${tab.toUpperCase()}${pageParam && `&cursor=${encodeURIComponent(pageParam)}`}`,
      ),
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  const change = (next: Tab) => {
    window.history.replaceState(null, '', next === 'upcoming' ? BOOKINGS_PATH : `?tab=${next}`);
    window.scrollTo(0, 0);
  };
  return (
    <>
      <Tabs label="예약 구분" tabs={TABS} current={tab} onChange={change} />
      <CursorList
        key={tab}
        query={query}
        itemKey={(booking) => booking.id}
        endText="모든 예약을 다 봤어요"
        renderItem={(booking) => <BookingCard booking={booking} />}
        empty={
          <EmptyState
            icon={CalendarDays}
            message={EMPTY[tab]}
            action={
              <ButtonLink href="/programs" variant="primary">
                프로그램 둘러보기
              </ButtonLink>
            }
          />
        }
      />
    </>
  );
}

function BookingCard({ booking }: { booking: Booking }) {
  const { coverImageUrl, firstSessionStartAt, id, people, sessionCount, status } = booking;
  return (
    <Link
      href={bookingPath(id)}
      className="flex h-full gap-4 rounded-card border border-divider bg-card p-4 shadow-card"
    >
      <Photo src={coverImageUrl} alt="대표 사진" className="size-20 shrink-0 rounded-control" lazy />
      <div className="flex min-w-0 flex-1 flex-col items-start gap-1">
        <div className="flex flex-wrap gap-1">
          <BookingBadge status={status} />
          {booking.programDeleted && <DeletedProgramBadge />}
        </div>
        <h2 className="max-w-full text-subtitle break-words">{booking.programTitle}</h2>
        <p className="text-caption text-text-muted tabular-nums">
          {formatDateTime(firstSessionStartAt)}
          {sessionCount > 1 && ` 외 ${sessionCount - 1}회`}
          {' · '}
          <span className="whitespace-nowrap">{people}명</span>
        </p>
      </div>
    </Link>
  );
}
