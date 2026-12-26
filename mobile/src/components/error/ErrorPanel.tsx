import { useRouter } from 'expo-router';
import type { LucideIcon } from 'lucide-react-native';
import { View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useColors } from '@/lib/theme/useColors';

type ErrorPanelProps = {
  icon: LucideIcon;
  title: string;
  body: string;
  /** 없으면 이전 화면 버튼을 보인다 */
  onRetry?: () => void;
  /** 이 화면에서 할 수 있는 다른 일 */
  link?: { label: string; onPress: () => void };
};

/** 오류 화면 E-01~E-03의 공통 모양. Screen 안에 둔다 (001 web-routes 3장) */
export function ErrorPanel({ icon: Icon, title, body, onRetry, link }: ErrorPanelProps) {
  const router = useRouter();
  const colors = useColors();
  const goHome = () => router.dismissTo('/');
  const goBack = () => (router.canGoBack() ? router.back() : goHome());
  return (
    <View className="w-full max-w-[280px] flex-1 justify-center gap-2 self-center py-6">
      <View className="items-center">
        <Icon color={colors.textMuted} size={48} />
      </View>
      <AppText accessibilityRole="header" variant="display" className="text-center">
        {title}
      </AppText>
      <AppText tone="muted" className="mb-2 text-center">
        {body}
      </AppText>
      {onRetry ? (
        <>
          <Button variant="primary" onPress={onRetry}>
            다시 시도
          </Button>
          <Button onPress={goHome}>홈으로</Button>
        </>
      ) : (
        <>
          <Button variant="primary" onPress={goHome}>
            홈으로
          </Button>
          {link && <Button onPress={link.onPress}>{link.label}</Button>}
          <Button onPress={goBack}>이전 화면</Button>
        </>
      )}
    </View>
  );
}
