import { View } from 'react-native';

/** 짧은 내용을 세로 가운데보다 조금 위에 두는 틀. 스크롤되는 Screen 안에 두며, 자리가 모자라면 위에서부터 스크롤된다 (ui-design 6장) */
export function Centered({ children }: { children: React.ReactNode }) {
  return (
    <View className="grow gap-5">
      <View style={{ flexGrow: 2 }} />
      {children}
      <View style={{ flexGrow: 3 }} />
    </View>
  );
}
