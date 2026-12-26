import Check from 'lucide-react-native/icons/check';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type Option<T> = { value: T; label: string };

type OptionRowProps = { role: 'checkbox' | 'radio'; label: string; checked: boolean; onPress: () => void };

function OptionRow({ role, label, checked, onPress }: OptionRowProps) {
  const colors = useColors();
  return (
    <Pressable
      accessibilityRole={role}
      accessibilityLabel={label}
      accessibilityState={{ checked }}
      onPress={onPress}
      className="min-h-12 flex-row items-center gap-2.5"
    >
      <View
        className={`size-5 items-center justify-center border ${role === 'radio' ? 'rounded-pill' : 'rounded'} ${checked ? 'border-primary bg-primary' : 'border-input-border bg-background'}`}
      >
        {checked && <Check color={colors.onPrimary} size={14} strokeWidth={3} />}
      </View>
      <AppText className="flex-1">{label}</AppText>
    </Pressable>
  );
}

type CheckListProps<T> = { options: Option<T>[]; selected: T[]; onChange: (selected: T[]) => void };

/** 여러 개를 고르는 목록 */
export function CheckList<T extends string | number>({ options, selected, onChange }: CheckListProps<T>) {
  // 경로를 거쳐 돌아오는 값은 한 박자 늦으므로, 잇달아 고른 값이 빠지지 않게 따로 둠
  const [checked, setChecked] = useState(selected);
  const [applied, setApplied] = useState(selected.join());
  if (applied !== selected.join()) {
    setApplied(selected.join());
    setChecked(selected);
  }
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
