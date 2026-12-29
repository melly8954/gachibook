import type { components } from '@gachibook/api-types';
import { formatDateTime, groupSchedulesByMonth, sessionSummary, STATUS_LABELS } from '@gachibook/shared';
import Check from 'lucide-react-native/icons/check';
import { useState } from 'react';
import { Pressable, ScrollView, View } from 'react-native';

import { StatusBadge } from '@/components/display/StatusBadge';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useColors } from '@/lib/theme/useColors';

const FIRST_COUNT = 5;

type ScheduleListProps = {
  /** 첫 회차 시작 전인 일정. 가까운 순 */
  schedules: components['schemas']['UpcomingSchedule'][];
  selectedId: number | null;
  onSelect: (id: number) => void;
};

/** C-03의 일정 목록과 고르기. 두 달 이상에 걸치면 월 버튼으로 한 달씩 보인다 (007 C-03) */
export function ScheduleList({ schedules, selectedId, onSelect }: ScheduleListProps) {
  const [chosen, setChosen] = useState<string | null>(null);
  const colors = useColors();
  const months = groupSchedulesByMonth(schedules);
  const month = months.find(({ key }) => key === chosen) ?? months[0];
  if (!month) {
    return <AppText tone="muted">지금 신청할 수 있는 일정이 없어요</AppText>;
  }
  return (
    <View className="gap-3">
      {months.length > 1 && (
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerClassName="gap-2">
          {months.map(({ key, name, schedules: inMonth }) => {
            const isShown = key === month.key;
            // 다른 달을 보는 동안에도 고른 일정이 어느 달인지 알게 함
            const hasSelected = inMonth.some(({ id }) => id === selectedId);
            return (
              <Pressable
                key={key}
                accessibilityRole="button"
                accessibilityLabel={[name, `일정 ${inMonth.length}개`, hasSelected && '고른 일정이 있는 달']
                  .filter(Boolean)
                  .join(', ')}
                accessibilityState={{ selected: isShown }}
                onPress={() => setChosen(key)}
                className={`min-h-12 flex-row items-center gap-1 rounded-pill border px-4 ${isShown ? 'border-primary-fill bg-selected' : 'border-divider'}`}
              >
                {hasSelected && <Check color={isShown ? colors.selectedText : colors.text} size={16} />}
                <AppText variant="label" tone={isShown ? 'selected' : 'default'}>{`${name} ${inMonth.length}`}</AppText>
              </Pressable>
            );
          })}
        </ScrollView>
      )}
      <Rows key={month.key} schedules={month.schedules} selectedId={selectedId} onSelect={onSelect} />
    </View>
  );
}

/** 마감된 일정은 보이되 고를 수 없다 */
function Rows({ schedules, selectedId, onSelect }: ScheduleListProps) {
  const [isExpanded, setIsExpanded] = useState(false);
  const shown = isExpanded ? schedules : schedules.slice(0, FIRST_COUNT);
  return (
    <View accessibilityRole="radiogroup" accessibilityLabel="일정 선택" className="gap-2">
      {shown.map(({ id, sessions, status, remainingSeats }) => {
        const isOpen = status === 'OPEN';
        const isSelected = id === selectedId;
        const summary = sessionSummary(sessions);
        const tone = isSelected ? 'selected' : isOpen ? 'default' : 'disabled';
        const look = isSelected
          ? 'border-primary-fill bg-selected'
          : isOpen
            ? 'border-input-border'
            : 'border-transparent bg-surface';
        return (
          <Pressable
            key={id}
            accessibilityRole="radio"
            accessibilityState={{ checked: isSelected, disabled: !isOpen }}
            disabled={!isOpen}
            onPress={() => onSelect(id)}
            className={`min-h-12 flex-row items-center justify-between gap-3 rounded-control border px-4 py-3 ${look}`}
          >
            <View className="flex-1">
              <AppText bold tone={tone}>
                {formatDateTime(sessions[0]!)}
              </AppText>
              {summary && (
                <AppText variant="caption" tone={tone === 'default' ? 'muted' : tone}>
                  {summary}
                </AppText>
              )}
            </View>
            {isOpen ? (
              <AppText tone={tone}>{`${remainingSeats}자리 남음`}</AppText>
            ) : (
              <StatusBadge tone="gray" label={STATUS_LABELS.scheduleBadge[status]} />
            )}
          </Pressable>
        );
      })}
      {shown.length < schedules.length && (
        <Button variant="text" onPress={() => setIsExpanded(true)}>
          더 보기
        </Button>
      )}
    </View>
  );
}
