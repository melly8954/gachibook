import { View, type ViewProps } from 'react-native';

import { AppText } from '@/components/ui/AppText';

type SectionProps = Pick<ViewProps, 'onLayout' | 'children'> & {
  title: string;
  /** 제목 오른쪽의 링크나 버튼 */
  action?: React.ReactNode;
};

/** 제목이 있는 내용 묶음 */
export function Section({ title, action, onLayout, children }: SectionProps) {
  return (
    <View onLayout={onLayout} className="gap-3">
      <View className="flex-row items-center justify-between gap-3">
        <AppText accessibilityRole="header" variant="title" className="flex-1">
          {title}
        </AppText>
        {action}
      </View>
      {children}
    </View>
  );
}
