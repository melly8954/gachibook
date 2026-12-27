import { useLocalSearchParams } from 'expo-router';
import { ScrollView } from 'react-native';

import { BookingDetail } from '@/components/booking/BookingDetail';
import { NotFound } from '@/components/error/NotFound';
import { Screen } from '@/components/layout/Screen';
import { MemberOnly } from '@/components/member/MemberOnly';
import { useSeen } from '@/lib/list/useSeen';
import { isId } from '@/lib/route/isId';

/** C-06 내 예약 상세 (008 FR-006, FR-011, FR-015) */
export default function BookingScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { seen, scrollProps, onTargetLayout } = useSeen();
  return (
    <Screen title="예약 상세" scroll={false}>
      <ScrollView {...scrollProps} contentContainerClassName="grow p-4">
        {isId(id) ? (
          <MemberOnly>
            {() => <BookingDetail key={id} id={id} mapSeen={seen} onMapLayout={onTargetLayout} />}
          </MemberOnly>
        ) : (
          <NotFound />
        )}
      </ScrollView>
    </Screen>
  );
}
