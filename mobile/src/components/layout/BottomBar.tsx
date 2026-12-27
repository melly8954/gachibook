import { View } from 'react-native';

/** 화면 아래에 고정한 주 버튼의 자리. `scroll={false}`인 Screen에서 스크롤되는 내용 뒤에 둔다 (ui-design 6장) */
export const BottomBar = ({ children }: { children: React.ReactNode }) => (
  <View className="gap-2 border-t border-divider bg-background px-4 pb-4 pt-3">{children}</View>
);
