import { errorKind, POLITE_COPY, type ApiClientError } from '@gachibook/shared';
import TriangleAlert from 'lucide-react-native/icons/triangle-alert';
import { View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useColors } from '@/lib/theme/useColors';

export const isConflict = (error: unknown): error is ApiClientError =>
  ['conflictModified', 'alreadyProcessed'].includes(errorKind(error));

type ConflictNoticeProps = {
  error: ApiClientError;
  /** 이미 처리된 건의 현재 상태 값을 화면 이름으로 바꾼다 */
  statusLabel?: (status: string) => string;
  loading?: boolean;
  onReload: () => void;
};

/** 다른 사용자가 먼저 수정했거나 처리했을 때의 안내와 다시 불러오기 (001 FR-022) */
export function ConflictNotice({ error, statusLabel, loading, onReload }: ConflictNoticeProps) {
  const colors = useColors();
  const processed = errorKind(error) === 'alreadyProcessed';
  const status = processed ? currentStatus(error) : null;
  return (
    <View
      accessibilityRole="alert"
      accessibilityLiveRegion="assertive"
      className="gap-3 rounded-control bg-badge-yellow px-4 py-3"
    >
      <View className="flex-row gap-3">
        <TriangleAlert color={colors.warning} size={20} />
        <View className="flex-1">
          <AppText bold tone="warning">
            {processed ? POLITE_COPY.processedTitle : POLITE_COPY.modifiedTitle}
          </AppText>
          {!processed && <AppText tone="warning">{POLITE_COPY.modifiedBody}</AppText>}
          {status && statusLabel && <AppText tone="warning">{`현재 상태: ${statusLabel(status)}`}</AppText>}
        </View>
      </View>
      <Button onPress={onReload} loading={loading}>
        최신 내용 불러오기
      </Button>
    </View>
  );
}

/** 이미 처리된 건의 현재 상태 값 */
export function currentStatus({ details }: ApiClientError): string | null {
  const status = (details as { currentStatus?: unknown } | null)?.currentStatus;
  return typeof status === 'string' ? status : null;
}
