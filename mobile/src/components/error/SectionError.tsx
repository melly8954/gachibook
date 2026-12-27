import { POLITE_COPY } from '@gachibook/shared';
import CircleAlert from 'lucide-react-native/icons/circle-alert';
import { View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useColors } from '@/lib/theme/useColors';

/** 화면의 한 영역만 불러오지 못했을 때 그 자리에 두는 안내 (001 FR-013). 화면 전체의 오류는 ErrorScreen이 맡는다 */
export function SectionError({ onRetry, loading }: { onRetry: () => void; loading: boolean }) {
  const colors = useColors();
  return (
    <View accessibilityRole="alert" className="items-center gap-3 rounded-control bg-surface px-4 py-6">
      <CircleAlert color={colors.textMuted} size={32} />
      <AppText className="text-center">{POLITE_COPY.temporaryTitle}</AppText>
      <Button onPress={onRetry} loading={loading}>
        다시 시도
      </Button>
    </View>
  );
}
