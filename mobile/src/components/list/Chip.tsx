import ChevronDown from 'lucide-react-native/icons/chevron-down';
import { Pressable } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type ChipProps = {
  children: string;
  selected: boolean;
  onPress: () => void;
  /** 누르면 고르기 창을 여는 칩 */
  opensMenu?: boolean;
};

/** 필터 칩 (ui-design 8장 "칩과 상태 배지") */
export function Chip({ children, selected, onPress, opensMenu = false }: ChipProps) {
  const colors = useColors();
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={children}
      accessibilityState={{ selected }}
      onPress={onPress}
      // 보이는 높이 36px, 누르는 영역 48px (ui-design 8장)
      hitSlop={{ top: 6, bottom: 6 }}
      className={`min-h-9 flex-row items-center gap-1 rounded-pill border px-3 ${selected ? 'border-primary-fill bg-selected' : 'border-divider bg-background'}`}
    >
      <AppText variant="label" tone={selected ? 'selected' : 'default'}>
        {children}
      </AppText>
      {opensMenu && <ChevronDown color={selected ? colors.selectedText : colors.text} size={16} />}
    </Pressable>
  );
}
