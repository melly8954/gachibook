import X from 'lucide-react-native/icons/x';
import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useColors } from '@/lib/theme/useColors';

export type AppliedCondition = {
  /** 예: 지역: 서울 */
  label: string;
  onRemove: () => void;
};

type AppliedConditionsProps = {
  conditions: AppliedCondition[];
  /** 없으면 처음 조건 그대로라 초기화 버튼을 두지 않는다 */
  onReset?: () => void;
  totalElements: number;
  sortLabel: string;
  /** 정렬 바꾸기 */
  children?: React.ReactNode;
};

/** 목록 위의 적용 중인 조건, 정렬, 결과 건수 (001 FR-019) */
export function AppliedConditions({ conditions, onReset, totalElements, sortLabel, children }: AppliedConditionsProps) {
  const colors = useColors();
  return (
    <View className="mb-4 gap-2">
      {(conditions.length > 0 || onReset) && (
        <View className="flex-row flex-wrap items-center gap-2">
          {conditions.map(({ label, onRemove }) => (
            <Pressable
              key={label}
              accessibilityRole="button"
              accessibilityLabel={`${label} 해제`}
              onPress={onRemove}
              // 보이는 높이 36px, 누르는 영역 48px (ui-design 8장)
              hitSlop={{ top: 6, bottom: 6 }}
              className="min-h-9 flex-row items-center gap-1 rounded-pill border border-primary-fill bg-selected px-3"
            >
              <AppText variant="label" tone="selected">
                {label}
              </AppText>
              <X color={colors.selectedText} size={16} />
            </Pressable>
          ))}
          {onReset && (
            <Button variant="text" onPress={onReset}>
              조건 초기화
            </Button>
          )}
        </View>
      )}
      <View className="flex-row items-center justify-between gap-3">
        <AppText variant="caption" tone="muted" className="flex-1">
          {`${String(totalElements).replace(/\B(?=(\d{3})+$)/g, ',')}건 · ${sortLabel}`}
        </AppText>
        {children}
      </View>
    </View>
  );
}
