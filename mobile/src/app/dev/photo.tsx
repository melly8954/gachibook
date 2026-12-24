import { useLocalSearchParams } from 'expo-router';
import { View } from 'react-native';

import { Photo } from '@/components/display/Photo';
import { Screen } from '@/components/layout/Screen';
import { AppText } from '@/components/ui/AppText';

/** 서버에 올린 사진이 휴대폰에서 보이는지 확인한다. 주소는 `url` 쿼리로 받는다 (001 quickstart 2장) */
export default function DevPhotoScreen() {
  const { url } = useLocalSearchParams<{ url?: string }>();
  return (
    <Screen title="서버 사진">
      <View className="gap-3">
        <Photo src={url} alt="서버 사진" className="aspect-[4/3] w-full rounded-card" />
        <AppText tone="muted">{url ?? '주소 끝에 ?url=<사진 주소>를 붙여 열어 주세요.'}</AppText>
      </View>
    </Screen>
  );
}
