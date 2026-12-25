import { View } from 'react-native';

import { AppText } from '@/components/ui/AppText';

type FormHeadingProps = { title: string; description: string; center?: boolean };

/** 양식 앞에서 할 일을 알리는 큰 제목과 설명 (ui-design 6장) */
export function FormHeading({ title, description, center = false }: FormHeadingProps) {
  const align = center ? 'text-center' : '';
  return (
    <View className="gap-2 pb-3">
      <AppText accessibilityRole="header" variant="display" className={align}>
        {title}
      </AppText>
      <AppText tone="muted" className={align}>
        {description}
      </AppText>
    </View>
  );
}
