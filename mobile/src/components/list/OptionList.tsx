import Check from 'lucide-react-native/icons/check';
import Minus from 'lucide-react-native/icons/minus';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type Option<T> = { value: T; label: string };

type OptionRowProps = {
  role: 'checkbox' | 'radio';
  label: string;
  checked: boolean;
  /** 일부만 고름 */
  isPartial?: boolean;
  onPress: () => void;
};

/** 고르기 칸 한 줄 */
export function OptionRow({ role, label, checked, isPartial = false, onPress }: OptionRowProps) {
  const colors = useColors();
  return (
    <Pressable
      accessibilityRole={role}
      accessibilityLabel={label}
      accessibilityState={{ checked: isPartial ? 'mixed' : checked }}
      onPress={onPress}
      className="min-h-12 flex-row items-center gap-2.5"
    >
      <View
        className={`size-5 items-center justify-center border ${role === 'radio' ? 'rounded-pill' : 'rounded'} ${checked || isPartial ? 'border-primary bg-primary' : 'border-input-border bg-background'}`}
      >
        {checked && <Check color={colors.onPrimary} size={14} strokeWidth={3} />}
        {isPartial && <Minus color={colors.onPrimary} size={14} strokeWidth={3} />}
      </View>
      <AppText className="flex-1">{label}</AppText>
    </Pressable>
  );
}

/** 경로를 거쳐 돌아오는 값은 한 박자 늦으므로, 잇달아 고른 값이 빠지지 않게 따로 든다 */
export function usePicked<T>(selected: T): [T, (picked: T) => void] {
  const [picked, setPicked] = useState(selected);
  const [applied, setApplied] = useState(JSON.stringify(selected));
  if (applied !== JSON.stringify(selected)) {
    setApplied(JSON.stringify(selected));
    setPicked(selected);
  }
  return [picked, setPicked];
}

type CheckListProps<T> = { options: Option<T>[]; selected: T[]; onChange: (selected: T[]) => void };

/** 여러 개를 고르는 목록 */
export function CheckList<T extends string | number>({ options, selected, onChange }: CheckListProps<T>) {
  const [checked, setChecked] = usePicked(selected);
  const toggle = (value: T) => {
    const next = checked.includes(value) ? checked.filter((one) => one !== value) : [...checked, value];
    setChecked(next);
    onChange(next);
  };
  return options.map(({ value, label }) => (
    <OptionRow
      key={value}
      role="checkbox"
      label={label}
      checked={checked.includes(value)}
      onPress={() => toggle(value)}
    />
  ));
}

type RadioListProps<T> = { options: readonly Option<T>[]; selected: T; onChange: (value: T) => void };

/** 하나만 고르는 목록 */
export function RadioList<T extends string>({ options, selected, onChange }: RadioListProps<T>) {
  return (
    <View accessibilityRole="radiogroup">
      {options.map(({ value, label }) => (
        <OptionRow
          key={value}
          role="radio"
          label={label}
          checked={value === selected}
          onPress={() => onChange(value)}
        />
      ))}
    </View>
  );
}
