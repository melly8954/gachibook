import type { components } from '@gachibook/api-types';
import type { LucideIcon } from 'lucide-react-native';
import ChevronLeft from 'lucide-react-native/icons/chevron-left';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import { useRef, useState } from 'react';
import { Pressable, ScrollView, type ScrollViewInstance, useWindowDimensions, View } from 'react-native';

import { Photo } from '@/components/display/Photo';
import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type ProgramPhotosProps = {
  title: string;
  /** 보일 순서. 첫 장이 대표 사진이다 */
  photos: components['schemas']['Photo'][];
  /** 사진을 불러오지 못했을 때 쓸 카테고리의 표시 순서와 아이콘 */
  categoryOrder: number;
  icon: LucideIcon;
};

/** C-03의 사진 넘겨 보기. 화면 폭을 채우며, 밀거나 버튼으로 넘긴다 (007 C-03) */
export function ProgramPhotos({ title, photos, categoryOrder, icon }: ProgramPhotosProps) {
  const track = useRef<ScrollViewInstance>(null);
  const { width } = useWindowDimensions();
  const [index, setIndex] = useState(0);
  // 큰 사진 10장을 한꺼번에 받지 않게 본 곳의 다음 장까지만 불러옴
  const [loadedCount, setLoadedCount] = useState(2);

  const onScroll = (x: number) => {
    const next = Math.min(Math.max(Math.round(x / width), 0), photos.length - 1);
    setIndex(next);
    setLoadedCount((count) => Math.max(count, next + 2));
  };
  const show = (next: number) => track.current?.scrollTo({ x: next * width });

  return (
    <View>
      <ScrollView
        ref={track}
        horizontal
        pagingEnabled
        showsHorizontalScrollIndicator={false}
        scrollEventThrottle={32}
        onScroll={({ nativeEvent }) => onScroll(nativeEvent.contentOffset.x)}
      >
        {photos.map(({ url }, order) => (
          <View key={url} style={{ width }} className="aspect-[3/2] bg-surface">
            {order < loadedCount && (
              <Photo
                src={url}
                alt={`${title} 사진 ${order + 1}`}
                categoryOrder={categoryOrder}
                icon={icon}
                className="size-full"
              />
            )}
          </View>
        ))}
      </ScrollView>
      {photos.length > 1 && (
        <>
          {index > 0 && (
            <TurnButton label="이전 사진" icon={ChevronLeft} side="left-3" onPress={() => show(index - 1)} />
          )}
          {index < photos.length - 1 && (
            <TurnButton label="다음 사진" icon={ChevronRight} side="right-3" onPress={() => show(index + 1)} />
          )}
          <View
            accessibilityLiveRegion="polite"
            pointerEvents="none"
            className="absolute bottom-3 right-3 rounded-pill bg-card px-3 py-1"
          >
            <AppText variant="label">{`${index + 1} / ${photos.length}`}</AppText>
          </View>
        </>
      )}
    </View>
  );
}

type TurnButtonProps = { label: string; icon: LucideIcon; side: string; onPress: () => void };

function TurnButton({ label, icon: Icon, side, onPress }: TurnButtonProps) {
  const colors = useColors();
  return (
    <View pointerEvents="box-none" className={`absolute inset-y-0 justify-center ${side}`}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        onPress={onPress}
        className="size-12 items-center justify-center rounded-pill bg-card"
      >
        <Icon color={colors.text} size={24} />
      </Pressable>
    </View>
  );
}
