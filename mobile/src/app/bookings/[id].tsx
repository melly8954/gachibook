import { useLocalSearchParams } from 'expo-router';
import { useRef } from 'react';
import { ScrollView, type ScrollViewInstance } from 'react-native';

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
  const scroller = useRef<ScrollViewInstance>(null);
  const hostTop = useRef(0);
  return (
    <Screen title="예약 상세" scroll={false}>
      <ScrollView ref={scroller} {...scrollProps} contentContainerClassName="grow p-4">
        {isId(id) ? (
          <MemberOnly>
            {() => (
              <BookingDetail
                key={id}
                id={id}
                mapSeen={seen}
                onMapLayout={onTargetLayout}
                onHostPress={() => scroller.current?.scrollTo({ y: hostTop.current })}
                onHostLayout={({ nativeEvent }) => {
                  hostTop.current = nativeEvent.layout.y;
                }}
              />
            )}
          </MemberOnly>
        ) : (
          <NotFound />
        )}
      </ScrollView>
    </Screen>
  );
}
