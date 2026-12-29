import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';

type TabsProps<T extends string> = {
  label: string;
  /** 값과 이름. 적은 순서로 보인다 */
  tabs: Record<T, string>;
  current: T;
  onChange: (tab: T) => void;
  /** 같은 줄의 오른쪽에 두는 건수나 버튼 */
  action?: React.ReactNode;
};

/** 화면 안 탭 (ui-design 8장) */
export function Tabs<T extends string>({ label, tabs, current, onChange, action }: TabsProps<T>) {
  return (
    <View className="flex-row flex-wrap justify-between border-b border-divider px-4">
      <View accessibilityRole="tablist" accessibilityLabel={label} className="flex-row">
        {(Object.entries(tabs) as [T, string][]).map(([tab, name]) => {
          const selected = tab === current;
          return (
            <Pressable
              key={tab}
              accessibilityRole="tab"
              accessibilityLabel={name}
              accessibilityState={{ selected }}
              onPress={() => onChange(tab)}
              className={`min-h-12 items-center justify-center border-b-2 px-3 ${selected ? 'border-primary' : 'border-transparent'}`}
            >
              <AppText bold={selected} tone={selected ? 'default' : 'muted'}>
                {name}
              </AppText>
            </Pressable>
          );
        })}
      </View>
      {action}
    </View>
  );
}
