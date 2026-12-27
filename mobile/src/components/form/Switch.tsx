import { Pressable, View } from 'react-native';

type SwitchProps = {
  checked: boolean;
  /** 화면 낭독기가 읽는 이름. 켜고 끄는 대상을 함께 적는다 */
  label: string;
  disabled?: boolean;
  onChange: (checked: boolean) => void;
};

/** 누르면 바로 저장하는 켜고 끄기 */
export function Switch({ checked, label, disabled = false, onChange }: SwitchProps) {
  return (
    <Pressable
      accessibilityRole="switch"
      accessibilityLabel={label}
      accessibilityState={{ checked, disabled }}
      disabled={disabled}
      // 보이는 크기는 웹과 같게 두고 누르는 영역만 48px로 넓힘
      hitSlop={{ top: 12, bottom: 12, left: 2, right: 2 }}
      onPress={() => onChange(!checked)}
      className={`h-6 w-11 justify-center rounded-pill p-0.5 ${checked ? 'items-end bg-primary' : 'items-start bg-input-border'} ${disabled ? 'opacity-40' : ''}`}
    >
      <View className="size-5 rounded-pill bg-background" />
    </Pressable>
  );
}
