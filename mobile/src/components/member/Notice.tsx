import Info from 'lucide-react-native/icons/info';
import { View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

/** 화면 안에 남아 있는 안내 상자 */
export function Notice({ children }: { children: string }) {
  const colors = useColors();
  return (
    <View accessibilityLiveRegion="polite" className="flex-row gap-2 rounded-control bg-surface px-4 py-3">
      <Info color={colors.info} size={20} />
      <AppText className="flex-1">{children}</AppText>
    </View>
  );
}
