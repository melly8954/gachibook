import { groupSessionsByMonth } from '@gachibook/shared';
import { View } from 'react-native';

import { AppText } from '@/components/ui/AppText';

type SessionDatesProps = {
  /** 시간 순서 */
  startAts: string[];
  /** 지난 회차의 수 */
  pastCount?: number;
  /** 다음 회차의 순서(0부터) */
  nextOrder?: number | null;
};

/** 과정형의 모든 회차 날짜를 월별로 보인다 (007 contracts/screens.md 5장, ui-design 8장) */
export function SessionDates({ startAts, pastCount = 0, nextOrder = null }: SessionDatesProps) {
  const { time, months } = groupSessionsByMonth(startAts);
  return (
    <View className="gap-3">
      {time && <AppText>{`${startAts.length}회 모두 ${time}에 시작해요.`}</AppText>}
      {months.map(({ name, sessions }) => (
        <View key={name} className="gap-2">
          <AppText bold>{name}</AppText>
          <View className="flex-row flex-wrap gap-2">
            {sessions.map(({ order, label }) => {
              const isNext = order === nextOrder;
              const isPast = order < pastCount;
              const look = isNext
                ? 'border-primary-fill bg-selected'
                : isPast
                  ? 'border-transparent bg-surface'
                  : 'border-divider';
              return (
                <View key={order} className={`min-h-10 justify-center rounded-control border px-2.5 ${look}`}>
                  <AppText
                    tone={isNext ? 'selected' : isPast ? 'muted' : 'default'}
                    accessibilityLabel={isNext ? `다음 회차 ${label}` : isPast ? `지난 회차 ${label}` : undefined}
                  >
                    {label}
                  </AppText>
                </View>
              );
            })}
          </View>
        </View>
      ))}
    </View>
  );
}
