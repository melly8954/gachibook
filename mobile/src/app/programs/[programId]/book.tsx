import { useLocalSearchParams } from 'expo-router';

import { BookingForm } from '@/components/booking/BookingForm';
import { NotFound } from '@/components/error/NotFound';
import { Screen } from '@/components/layout/Screen';
import { MemberOnly } from '@/components/member/MemberOnly';
import { bookPath } from '@/lib/booking/bookings';
import { isId } from '@/lib/route/isId';

type Params = { programId: string; scheduleId?: string | string[]; people?: string | string[] };

/** C-04 예약 신청 (008 FR-001, FR-004, FR-013) */
export default function BookScreen() {
  const { programId, scheduleId, people } = useLocalSearchParams<Params>();
  if (!isId(programId) || !isId(scheduleId)) {
    return (
      <Screen title="예약 신청">
        <NotFound />
      </Screen>
    );
  }
  const chosen = typeof people === 'string' ? people : undefined;
  return (
    <Screen title="예약 신청" scroll={false}>
      <MemberOnly padded next={bookPath(programId, scheduleId, chosen)}>
        {(member) => <BookingForm programId={programId} scheduleId={scheduleId} people={chosen} member={member} />}
      </MemberOnly>
    </Screen>
  );
}
