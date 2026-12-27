import { KEYWORD_MAX_LENGTH } from '@gachibook/shared';
import Search from 'lucide-react-native/icons/search';
import { useState } from 'react';
import { TextInput, type TextInputInstance, type TextInputProps, View } from 'react-native';

import { useColors } from '@/lib/theme/useColors';

type SearchInputProps = Pick<TextInputProps, 'value' | 'onChangeText' | 'onFocus' | 'onBlur'> & {
  ref?: React.Ref<TextInputInstance>;
  label: string;
  placeholder: string;
  onSubmit: () => void;
};

/** 목록 위의 검색 칸. 키보드의 검색을 누르면 찾는다 */
export function SearchInput({ ref, label, placeholder, onSubmit, onFocus, onBlur, ...props }: SearchInputProps) {
  const colors = useColors();
  const [focused, setFocused] = useState(false);
  return (
    <View className="justify-center">
      <TextInput
        {...props}
        ref={ref}
        accessibilityLabel={label}
        placeholder={placeholder}
        placeholderTextColor={colors.textMuted}
        maxLength={KEYWORD_MAX_LENGTH}
        autoCorrect={false}
        returnKeyType="search"
        onSubmitEditing={onSubmit}
        onFocus={(event) => {
          setFocused(true);
          onFocus?.(event);
        }}
        onBlur={(event) => {
          setFocused(false);
          onBlur?.(event);
        }}
        className={`min-h-12 rounded-control bg-background py-2 text-body text-text ${focused ? 'border-2 border-primary pl-[47px] pr-[15px]' : 'border border-input-border pl-12 pr-4'}`}
      />
      <View pointerEvents="none" className="absolute left-4">
        <Search color={colors.textMuted} size={24} />
      </View>
    </View>
  );
}
