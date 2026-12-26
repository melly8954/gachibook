import { addRecentSearch, KEYWORD_MAX_LENGTH, normalizeSearch, removeRecentSearch } from '@gachibook/shared';
import Search from 'lucide-react-native/icons/search';
import X from 'lucide-react-native/icons/x';
import { useEffect, useRef, useState } from 'react';
import { Keyboard, Pressable, ScrollView, TextInput, type TextInputInstance, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { readRecentSearches, saveRecentSearches } from '@/lib/program/recentSearchStore';
import { useColors } from '@/lib/theme/useColors';

type SearchBoxProps = { keyword: string; onSearch: (keyword: string) => void };

/** 프로그램 검색창. 누르면 최근 검색어를 보이고, 고르면 바로 검색한다 (007 FR-004). 조건이 바뀌면 `key`로 새로 만든다 */
export function SearchBox({ keyword, onSearch }: SearchBoxProps) {
  const input = useRef<TextInputInstance>(null);
  const colors = useColors();
  const [text, setText] = useState(keyword);
  const [focused, setFocused] = useState(false);
  const [recent, setRecent] = useState<string[]>([]);

  // 안드로이드의 뒤로 가기는 키보드만 닫고 초점을 남기므로 최근 검색어도 함께 닫히게 함
  useEffect(() => {
    const hidden = Keyboard.addListener('keyboardDidHide', () => input.current?.blur());
    return () => hidden.remove();
  }, []);

  const search = async (searched: string) => {
    const next = normalizeSearch(searched);
    setText(next);
    input.current?.blur();
    onSearch(next);
    await saveRecentSearches(addRecentSearch(await readRecentSearches(), next));
  };
  const keep = (searches: string[]) => {
    setRecent(searches);
    void saveRecentSearches(searches);
  };

  return (
    <View className="gap-1">
      <View className="justify-center">
        <TextInput
          ref={input}
          accessibilityLabel="프로그램 검색"
          placeholder="프로그램, 호스트 검색"
          placeholderTextColor={colors.textMuted}
          value={text}
          onChangeText={setText}
          maxLength={KEYWORD_MAX_LENGTH}
          autoCorrect={false}
          returnKeyType="search"
          onSubmitEditing={() => void search(text)}
          onFocus={() => {
            setFocused(true);
            void readRecentSearches().then(setRecent);
          }}
          onBlur={() => setFocused(false)}
          className={`min-h-12 rounded-control bg-background py-2 text-body text-text ${focused ? 'border-2 border-primary pl-[47px] pr-[15px]' : 'border border-input-border pl-12 pr-4'}`}
        />
        <View pointerEvents="none" className="absolute left-4">
          <Search color={colors.textMuted} size={24} />
        </View>
      </View>
      {focused && recent.length > 0 && (
        <View className="rounded-card border border-divider bg-card p-2">
          <View className="flex-row items-center justify-between pl-2">
            <AppText variant="label" tone="muted">
              최근 검색어
            </AppText>
            <Button variant="text" onPress={() => keep([])}>
              모두 지우기
            </Button>
          </View>
          {/* 키보드가 열린 채로 눌러도 첫 누름에 검색되게 함 */}
          <ScrollView keyboardShouldPersistTaps="always" className="max-h-60 grow-0">
            {recent.map((one) => (
              <View key={one} className="flex-row items-center">
                <Pressable
                  accessibilityRole="button"
                  accessibilityLabel={one}
                  onPress={() => void search(one)}
                  className="min-h-12 flex-1 justify-center px-2"
                >
                  <AppText numberOfLines={1}>{one}</AppText>
                </Pressable>
                <Pressable
                  accessibilityRole="button"
                  accessibilityLabel={`${one} 지우기`}
                  onPress={() => keep(removeRecentSearch(recent, one))}
                  className="size-12 items-center justify-center"
                >
                  <X color={colors.textMuted} size={16} />
                </Pressable>
              </View>
            ))}
          </ScrollView>
        </View>
      )}
    </View>
  );
}
