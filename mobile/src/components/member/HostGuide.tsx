import type { components } from '@gachibook/api-types';
import { formatDateTime, STATUS_LABELS } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useIsFocused } from 'expo-router';
import ExternalLink from 'lucide-react-native/icons/external-link';
import { useEffect } from 'react';
import { AppState, Linking, Pressable, View } from 'react-native';

import { StatusBadge } from '@/components/display/StatusBadge';
import { useToast } from '@/components/feedback/Toast';
import { AppText } from '@/components/ui/AppText';
import { apiFetch } from '@/lib/api/client';
import { config } from '@/lib/config';
import { useRefetchOnFocus } from '@/lib/list/useRefetchOnFocus';
import { useColors } from '@/lib/theme/useColors';

type HostApplication = components['schemas']['HostApplicationView'];
type Guide = { badge?: React.ReactNode; lines: string[] };

/** 입점 신청의 상태마다 보이는 내용 */
function toGuide({ state, requestedAt, rejectReason }: Omit<HostApplication, 'content'>): Guide {
  switch (state) {
    case 'NONE':
    case 'RESIGNED':
      return { lines: ['웹 브라우저에서 열려요'] };
    case 'PENDING':
      return {
        badge: <StatusBadge tone="yellow" label={STATUS_LABELS.hostReview.PENDING} />,
        lines: [
          ...(requestedAt ? [`${formatDateTime(requestedAt)}에 신청했어요.`] : []),
          '신청한 내용은 웹 브라우저에서 볼 수 있어요.',
        ],
      };
    case 'REJECTED':
      return {
        badge: <StatusBadge tone="gray" label={STATUS_LABELS.hostReview.REJECTED} />,
        lines: [...(rejectReason ? [`사유: ${rejectReason}`] : []), '웹 브라우저에서 고쳐 다시 신청할 수 있어요.'],
      };
    case 'APPROVED':
      return {
        badge: <StatusBadge tone="green" label={STATUS_LABELS.host.ACTIVE} />,
        lines: ['호스트 센터는 PC 웹에서 쓸 수 있어요.'],
      };
    case 'SUSPENDED':
      return {
        badge: <StatusBadge tone="gray" label={STATUS_LABELS.host.SUSPENDED} />,
        lines: ['정지 사유는 PC 웹의 호스트 센터에서 볼 수 있어요.'],
      };
  }
}

/** 웹 전용인 호스트 기능의 안내와 입점 신청의 지금 상태 (005 FR-004, research R13) */
export function HostGuide({ host }: { host: boolean }) {
  const colors = useColors();
  const toast = useToast();
  const isFocused = useIsFocused();
  const query = useQuery({
    queryKey: ['host-application'],
    queryFn: () => apiFetch<HostApplication>('/api/me/host-application'),
  });
  const { refetch } = query;
  useRefetchOnFocus(query);
  useEffect(() => {
    if (!isFocused) {
      return;
    }
    // 브라우저에서 신청하고 돌아오면 화면은 그대로라 다시 받지 않으므로, 앱으로 돌아온 때에 받음
    const subscription = AppState.addEventListener('change', (state) => {
      if (state === 'active') {
        void refetch({ cancelRefetch: false });
      }
    });
    return () => subscription.remove();
  }, [isFocused, refetch]);

  // 상태를 받지 못해도 내 정보와 신청하러 가는 길은 막지 않음
  const application = query.data ?? { state: host ? 'APPROVED' : 'NONE', requestedAt: null, rejectReason: null };
  const { badge, lines } = toGuide(application);
  // 호스트 센터는 데스크톱 전용이라 휴대폰에서 열지 않음 (ui-design 5장)
  const isHost = application.state === 'APPROVED' || application.state === 'SUSPENDED';
  const open = () =>
    Linking.openURL(`${config.webUrl}/me/host-application`).catch(() => toast.error('웹 브라우저를 열지 못했어요.'));

  const content = (
    <View className="flex-1 gap-1">
      <View className="flex-row flex-wrap items-center gap-2">
        <AppText>{isHost ? '호스트 센터' : '호스트 입점 신청'}</AppText>
        {badge}
      </View>
      {lines.map((line) => (
        <AppText key={line} variant="caption" tone="muted">
          {line}
        </AppText>
      ))}
    </View>
  );
  return (
    <View className="gap-2">
      <AppText accessibilityRole="header" variant="subtitle">
        호스트
      </AppText>
      {isHost ? (
        content
      ) : (
        <Pressable
          accessibilityRole="link"
          accessibilityHint="웹 브라우저로 이동"
          onPress={() => void open()}
          className="min-h-14 flex-row items-center justify-between gap-3 border-b border-divider py-2"
        >
          {content}
          <ExternalLink color={colors.textMuted} size={20} />
        </Pressable>
      )}
    </View>
  );
}
