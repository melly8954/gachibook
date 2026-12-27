import { useRouter } from 'expo-router';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import { Pressable, View } from 'react-native';

import { Screen } from '@/components/layout/Screen';
import { NotificationSettings } from '@/components/notification/NotificationSettings';
import { ThemePicker } from '@/components/theme/ThemePicker';
import { AppText } from '@/components/ui/AppText';
import { useMember } from '@/lib/member/session';
import { useColors } from '@/lib/theme/useColors';

/** C-17 설정 (001 FR-020, 003 FR-002). 로그인 전에도 연다 */
export default function SettingsScreen() {
  const router = useRouter();
  const { data: member } = useMember();
  return (
    <Screen title="설정">
      <View className="gap-8">
        <Section title="화면 모드">
          <ThemePicker />
          <AppText variant="caption" tone="muted">
            이 기기에만 적용돼요.
          </AppText>
        </Section>
        {member && (
          <Section title="알림">
            <NotificationSettings />
          </Section>
        )}
        <Section title="안내">
          <View>
            <LinkRow label="공지사항" onPress={() => router.push('/notices')} />
            <LinkRow
              label="약관 및 개인정보"
              onPress={() => router.push({ pathname: '/terms/[type]', params: { type: 'service' } })}
            />
          </View>
        </Section>
      </View>
    </Screen>
  );
}

function LinkRow({ label, onPress }: { label: string; onPress: () => void }) {
  const colors = useColors();
  return (
    <Pressable
      accessibilityRole="link"
      accessibilityLabel={label}
      onPress={onPress}
      className="min-h-14 flex-row items-center justify-between gap-3 border-b border-divider"
    >
      <AppText className="flex-1">{label}</AppText>
      <ChevronRight color={colors.textMuted} size={20} />
    </Pressable>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <View className="gap-2">
      <AppText accessibilityRole="header" variant="subtitle">
        {title}
      </AppText>
      {children}
    </View>
  );
}
