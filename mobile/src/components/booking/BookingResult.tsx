import type { components } from '@gachibook/api-types';
import { formatDateTime, formatSessions } from '@gachibook/shared';
import { useRouter } from 'expo-router';
import CircleCheck from 'lucide-react-native/icons/circle-check';
import { ScrollView, View } from 'react-native';

import { BottomBar } from '@/components/layout/BottomBar';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { bookingPath } from '@/lib/booking/bookings';
import { useColors } from '@/lib/theme/useColors';

import { BookingBadge } from './BookingBadge';

/** 신청 결과. 신청됨이면 자동 거절 기한을 함께 알린다 (008 C-04) */
export function BookingResult({ booking }: { booking: components['schemas']['MyBookingDetail'] }) {
  const router = useRouter();
  const colors = useColors();
  const { bookingNumber, id, people, program, rejectDueAt, sessionStartAts, status } = booking;
  return (
    <>
      <ScrollView contentContainerClassName="grow gap-6 p-4 pt-12">
        <View className="items-center gap-4">
          <CircleCheck color={colors.success} size={64} />
          {/* 양식이 사라진 자리의 결과를 화면 낭독기가 읽게 함 */}
          <View accessibilityLiveRegion="polite" className="gap-2">
            <AppText accessibilityRole="header" variant="display" className="text-center">
              {status === 'CONFIRMED' ? '예약이 확정됐어요' : '예약을 신청했어요'}
            </AppText>
            {status === 'REQUESTED' && rejectDueAt && (
              <AppText tone="muted" className="text-center">
                {`${formatDateTime(rejectDueAt)}까지 확정되지 않으면 자동으로 거절돼요.`}
              </AppText>
            )}
          </View>
        </View>
        <View className="gap-2 rounded-card border border-divider bg-card p-4">
          <View className="flex-row flex-wrap items-center gap-2">
            <BookingBadge status={status} />
            <AppText variant="caption" tone="muted">
              {bookingNumber}
            </AppText>
          </View>
          <AppText variant="subtitle">{program.title}</AppText>
          <AppText tone="muted">{`${formatSessions(sessionStartAts)} · ${people}명`}</AppText>
        </View>
      </ScrollView>
      <BottomBar>
        <Button variant="primary" onPress={() => router.push(bookingPath(id))}>
          예약 보기
        </Button>
        <Button onPress={() => router.dismissTo('/programs')}>다른 프로그램 둘러보기</Button>
      </BottomBar>
    </>
  );
}
