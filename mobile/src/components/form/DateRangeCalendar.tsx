import { formatDate, kstDateAfter } from '@gachibook/shared';
import ChevronLeft from 'lucide-react-native/icons/chevron-left';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import type { LucideIcon } from 'lucide-react-native';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

const WEEKDAYS = ['월', '화', '수', '목', '금', '토', '일'];

/** 한 주를 월요일부터 놓은 그 달의 날짜. 앞뒤 빈칸은 빈 글이다 */
function weeksOf(year: number, month: number): string[][] {
  const lead = (new Date(Date.UTC(year, month - 1, 1)).getUTCDay() + 6) % 7;
  const count = new Date(Date.UTC(year, month, 0)).getUTCDate();
  const prefix = `${year}-${String(month).padStart(2, '0')}-`;
  return Array.from({ length: Math.ceil((lead + count) / 7) }, (_, week) =>
    WEEKDAYS.map((_name, weekday) => {
      const day = week * 7 + weekday - lead + 1;
      return day >= 1 && day <= count ? prefix + String(day).padStart(2, '0') : '';
    }),
  );
}

type DateRange = { dateFrom: string; dateTo: string };
type DateRangeCalendarProps = DateRange & { onChange: (range: DateRange) => void };

/** 기간을 고르는 달력. 시작일을 누르고 종료일을 누른다. 시작일만 고르면 그날부터다. 지난 날짜는 고를 수 없다 */
export function DateRangeCalendar({ dateFrom, dateTo, onChange }: DateRangeCalendarProps) {
  const today = kstDateAfter(0);
  const [shown, setShown] = useState(() => (dateFrom > today ? dateFrom : today).slice(0, 7));
  const [year, month] = shown.split('-').map(Number);
  const move = (step: number) => setShown(new Date(Date.UTC(year, month - 1 + step, 1)).toISOString().slice(0, 7));
  const pick = (date: string) =>
    onChange(dateFrom && !dateTo && date >= dateFrom ? { dateFrom, dateTo: date } : { dateFrom: date, dateTo: '' });

  return (
    <View className="gap-1">
      <View className="flex-row items-center justify-between">
        <MoveButton label="이전 달" icon={ChevronLeft} disabled={shown <= today.slice(0, 7)} onPress={() => move(-1)} />
        <AppText bold accessibilityLiveRegion="polite">{`${year}년 ${month}월`}</AppText>
        <MoveButton label="다음 달" icon={ChevronRight} onPress={() => move(1)} />
      </View>
      <View className="flex-row">
        {WEEKDAYS.map((name) => (
          <AppText key={name} variant="caption" tone="muted" className="flex-1 text-center">
            {name}
          </AppText>
        ))}
      </View>
      {weeksOf(year, month).map((week, index) => (
        <View key={index} className="flex-row">
          {week.map((date, weekday) => {
            if (!date) {
              return <View key={weekday} className="h-12 flex-1" />;
            }
            const isPast = date < today;
            const isSelected = date === dateFrom || date === dateTo || (dateFrom < date && date < dateTo && !!dateFrom);
            return (
              <Pressable
                key={weekday}
                accessibilityRole="button"
                accessibilityLabel={formatDate(date)}
                accessibilityState={{ selected: isSelected, disabled: isPast }}
                disabled={isPast}
                onPress={() => pick(date)}
                className={`h-12 flex-1 items-center justify-center ${isSelected ? 'bg-selected' : ''}`}
              >
                <AppText tone={isPast ? 'disabled' : isSelected ? 'selected' : 'default'} bold={isSelected}>
                  {String(Number(date.slice(8)))}
                </AppText>
              </Pressable>
            );
          })}
        </View>
      ))}
    </View>
  );
}

type MoveButtonProps = { label: string; icon: LucideIcon; disabled?: boolean; onPress: () => void };

function MoveButton({ label, icon: Icon, disabled = false, onPress }: MoveButtonProps) {
  const colors = useColors();
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
      className="size-12 items-center justify-center"
    >
      <Icon color={disabled ? colors.textDisabled : colors.text} size={24} />
    </Pressable>
  );
}
