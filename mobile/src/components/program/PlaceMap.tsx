import { kakaoMapUrl } from '@gachibook/shared';
import { useEffect, useRef, useState } from 'react';
import { Linking, View } from 'react-native';
import { WebView } from 'react-native-webview';

import { useToast } from '@/components/feedback/Toast';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { config } from '@/lib/config';

const LIMIT_MS = 10_000;

type PlaceMapProps = {
  roadAddress: string;
  detailAddress: string | null;
  /** 지도 자리가 화면에 들어왔는지. 들어온 뒤에 불러온다 */
  seen?: boolean;
};

/** 장소의 지도와 주소. 지도가 없어도 주소는 늘 보인다 (007 FR-002). 예약 상세도 함께 쓴다 */
export function PlaceMap({ roadAddress, detailAddress, seen = true }: PlaceMapProps) {
  const toast = useToast();
  // 앱은 지도의 좌표를 모르므로 주소로 찾은 화면을 엶 (007 research R7)
  const findWay = () =>
    Linking.openURL(kakaoMapUrl(roadAddress)).catch(() => toast.error('카카오맵을 열지 못했어요. 다시 시도해 주세요.'));
  return (
    <View className="gap-2">
      {/* 상세 주소는 지도 업체에 보내지 않음. 지도를 없앤 뒤 주소가 바뀌면 새로 그림 */}
      <EmbeddedMap key={roadAddress} roadAddress={roadAddress} seen={seen} />
      {/* 길게 누르면 휴대폰의 복사 메뉴가 나옴 (007 FR-002) */}
      <AppText selectable>{detailAddress ? `${roadAddress}, ${detailAddress}` : roadAddress}</AppText>
      <Button className="self-start" onPress={() => void findWay()}>
        길찾기
      </Button>
    </View>
  );
}

const isDrawnMessage = (data: string) => {
  try {
    const message = JSON.parse(data) as { type?: string; status?: string } | null;
    return message?.type === 'map' ? message.status === 'drawn' : null;
  } catch {
    return null;
  }
};

/** 웹의 지도 화면을 보이는 웹뷰. 실패하거나 10초 안에 다 그렸다고 알리지 않으면 자리를 없앤다 (007 research R7) */
function EmbeddedMap({ roadAddress, seen }: { roadAddress: string; seen: boolean }) {
  const [failed, setFailed] = useState(false);
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);
  useEffect(() => {
    if (!seen) {
      return;
    }
    timer.current = setTimeout(() => setFailed(true), LIMIT_MS);
    return () => clearTimeout(timer.current);
  }, [seen]);

  if (failed) {
    return null;
  }
  const uri = `${config.webUrl}/embed/map?address=${encodeURIComponent(roadAddress)}`;
  const fail = () => setFailed(true);
  return (
    <View
      accessibilityLabel="지도"
      className="h-[140px] overflow-hidden rounded-control border border-divider bg-surface"
    >
      {seen && (
        <WebView
          source={{ uri }}
          onMessage={({ nativeEvent }) => {
            const isDrawn = isDrawnMessage(nativeEvent.data);
            if (isDrawn) {
              clearTimeout(timer.current);
            } else if (isDrawn === false) {
              fail();
            }
          }}
          onError={fail}
          onHttpError={fail}
          // 새 창으로 여는 링크도 아래에서 받게 함
          setSupportMultipleWindows={false}
          onShouldStartLoadWithRequest={({ url }) => {
            if (url === uri || url === 'about:blank') {
              return true;
            }
            // 지도 안의 바깥 링크는 휴대폰 브라우저로 엶
            if (/^https?:\/\//.test(url)) {
              Linking.openURL(url).catch(() => undefined);
            }
            return false;
          }}
        />
      )}
    </View>
  );
}
