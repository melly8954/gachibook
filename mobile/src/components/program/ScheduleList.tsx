import type { components } from '@gachibook/api-types';
import { formatDateTime, sessionSummary, STATUS_LABELS } from '@gachibook/shared';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { StatusBadge } from '@/components/display/StatusBadge';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';

const FIRST_COUNT = 5;

type ScheduleListProps = {
  /** 첫 회차 시작 전인 일정. 가까운 순 */
  schedules: components['schemas']['UpcomingSchedule'][];
  selectedId: number | null;
  onSelect: (id: number) => void;
};

/** C-03의 일정 목록과 고르기. 마감된 일정은 보이되 고를 수 없다 (007 C-03) */
export function ScheduleList({ schedules, selectedId, onSelect }: ScheduleListProps) {
  const [isExpanded, setIsExpanded] = useState(false);
  if (schedules.length === 0) {
    return <AppText tone="muted">지금 신청할 수 있는 일정이 없어요</AppText>;
  }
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
