import type { LucideIcon } from 'lucide-react-native';
import Minus from 'lucide-react-native/icons/minus';
import Plus from 'lucide-react-native/icons/plus';
import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type PeopleStepperProps = {
  value: number;
  /** 고를 수 있는 가장 많은 인원. 가장 적은 인원은 1명이다 */
  max: number;
  /** 칸 이름 옆의 보조 글자. 고를 수 있는 범위를 적는다. 없으면 이름과 버튼을 한 줄에 둔다 */
  hint?: string;
  disabled?: boolean;
  onChange: (value: number) => void;
};

/** 인원 고르기 (ui-design 8장 "수 고르기") */
export function PeopleStepper({ value, max, hint, disabled = false, onChange }: PeopleStepperProps) {
  return (
    <View className={hint ? 'gap-2' : 'flex-row items-center justify-between gap-2'}>
      <View className="flex-row flex-wrap items-baseline gap-x-2">
        <AppText bold>인원</AppText>
        {hint && (
          <AppText variant="caption" tone="muted">
            {hint}
          </AppText>
        )}
      </View>
      <View className="flex-row items-center gap-4">
        <StepButton
          icon={Minus}
          label="한 명 빼기"
          disabled={disabled || value <= 1}
          onPress={() => onChange(value - 1)}
        />
        <AppText accessibilityLiveRegion="polite" variant="subtitle" className="min-w-10 text-center">
          {`${value}명`}
        </AppText>
        <StepButton
          icon={Plus}
          label="한 명 더하기"
          disabled={disabled || value >= max}
          onPress={() => onChange(value + 1)}
        />
      </View>
    </View>
  );
}

type StepButtonProps = { icon: LucideIcon; label: string; disabled: boolean; onPress: () => void };

function StepButton({ icon: Icon, label, disabled, onPress }: StepButtonProps) {
  const colors = useColors();
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
      className={`size-12 items-center justify-center rounded-control ${disabled ? 'bg-surface dark:bg-divider' : 'border border-input-border bg-background active:bg-surface'}`}
    >
      <Icon color={disabled ? colors.textDisabled : colors.text} size={20} />
    </Pressable>
  );
}
