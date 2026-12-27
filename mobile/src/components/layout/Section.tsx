import { View, type ViewProps } from 'react-native';

import { AppText } from '@/components/ui/AppText';

type SectionProps = Pick<ViewProps, 'onLayout' | 'children'> & { title: string };

/** 제목이 있는 내용 묶음 */
export function Section({ title, onLayout, children }: SectionProps) {
  return (
    <View onLayout={onLayout} className="gap-3">
      <AppText accessibilityRole="header" variant="title">
        {title}
      </AppText>
      {children}
    </View>
  );
}
