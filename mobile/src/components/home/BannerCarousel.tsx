import type { components } from '@gachibook/api-types';
import { BANNER_INTERVAL_MS, bannerAt, bannerPath, bannerSlot, stepBanner } from '@gachibook/shared';
import { useIsFocused, useRouter, type Href } from 'expo-router';
import type { LucideIcon } from 'lucide-react-native';
import ChevronLeft from 'lucide-react-native/icons/chevron-left';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import Pause from 'lucide-react-native/icons/pause';
import Play from 'lucide-react-native/icons/play';
import { useEffect, useEffectEvent, useLayoutEffect, useRef, useState } from 'react';
import { AccessibilityInfo, AppState, Pressable, ScrollView, type ScrollViewInstance, View } from 'react-native';

import { Photo } from '@/components/display/Photo';
import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type Banner = components['schemas']['PublicBanner'];

/** 이 시간 동안 움직이지 않으면 스크롤이 멎은 것으로 봄 */
const SETTLE_MS = 150;

/**
 * 홈의 배너. 5초마다 저절로 넘어가고, 버튼과 손으로도 넘긴다. 규칙은 웹과 같다 (010 C-01, research R11)
 *
 * 두 장 이상이면 양 끝에 복제본을 두어 이어진 것처럼 민 뒤, 멎으면 원래 자리로 옮긴다.
 */
export function BannerCarousel({ banners }: { banners: Banner[] }) {
  const count = banners.length;
  const isMany = count > 1;
  const isFocused = useIsFocused();
  const track = useRef<ScrollViewInstance>(null);
  const settling = useRef<ReturnType<typeof setTimeout>>(undefined);
  const scrolled = useRef(0);
  /** 버튼이나 자동 넘김으로 가는 중인 자리. 손으로 밀면 없다 */
  const target = useRef<number | null>(null);
  const [width, setWidth] = useState(0);
  const [contentWidth, setContentWidth] = useState(0);
  const [shownId, setShownId] = useState(banners[0].id);
  // 다시 불러와 보던 배너가 없어졌으면 첫 배너
  const index = Math.max(
    banners.findIndex(({ id }) => id === shownId),
    0,
  );
  // 기기 설정을 알기 전에는 멈춰 두고 움직이지 않음
  const [playing, setPlaying] = useState(false);
  const [reduced, setReduced] = useState(true);
  const [touched, setTouched] = useState(false);
  const [dragged, setDragged] = useState(false);
  const [keyFocused, setKeyFocused] = useState(false);
  const [away, setAway] = useState(false);
  /** 마지막으로 바뀐 것이 직접 넘긴 것인지. 저절로 넘어간 것은 읽어 주지 않는다 */
  const [byHand, setByHand] = useState(false);
  const pressed = touched || dragged;
  const held = pressed || keyFocused || away || !isFocused;

  const moveTo = (slot: number, animated: boolean) => {
    track.current?.scrollTo({ x: slot * width, animated });
    if (!animated) {
      scrolled.current = slot * width;
    }
  };

  const show = (next: number, manual: boolean) => {
    setShownId(banners[next].id);
    setByHand(manual);
  };

  const turn = (step: 1 | -1, manual: boolean) => {
    const next = stepBanner(index, step, count);
    if (reduced) {
      target.current = bannerSlot(next);
      moveTo(target.current, false);
    } else {
      if (target.current !== null && target.current !== bannerSlot(index)) {
        // 복제본으로 가던 중이면 원래 자리에서 이어감
        moveTo(bannerSlot(index), false);
      }
      target.current = bannerSlot(index) + step;
      moveTo(target.current, true);
    }
    show(next, manual);
  };

  const settle = () => {
    // 누른 채 멈춘 동안에는 손 아래에서 자리를 옮기지 않음. 떼면 다시 기다린다
    if (!isMany || width === 0 || pressed) {
      return;
    }
    const slot = target.current ?? Math.round(scrolled.current / width);
    const at = bannerAt(slot, count);
    target.current = null;
    // 화면의 실제 픽셀에 맞추느라 생기는 작은 차이는 옮기지 않음
    if (Math.abs(scrolled.current - bannerSlot(at) * width) > 1) {
      moveTo(bannerSlot(at), false);
    }
    if (at !== index) {
      show(at, true);
    }
  };
  // 스크롤이 멎기를 기다리는 동안 다시 그려져도 마지막 상태로 처리
  const onSettled = useRef(settle);
  useEffect(() => {
    onSettled.current = settle;
  });
  const waitToSettle = () => {
    clearTimeout(settling.current);
    settling.current = setTimeout(() => onSettled.current(), SETTLE_MS);
  };
  const grab = () => {
    target.current = null;
    clearTimeout(settling.current);
  };

  const place = useEffectEvent(() => {
    target.current = null;
    if (isMany && width > 0) {
      moveTo(bannerSlot(index), false);
    }
  });
  const ids = banners.map(({ id }) => id).join();
  // 배너나 폭이 바뀌면 같은 배너의 자리도 달라지므로 다시 맞춤.
  // 내용의 폭이 정해지기 전에 옮긴 자리는 잘릴 수 있어 그 폭이 바뀔 때도 맞춘다
  useLayoutEffect(() => place(), [ids, width, contentWidth]);
  useEffect(() => () => clearTimeout(settling.current), []);

  const onTime = useEffectEvent(() => turn(1, false));
  useEffect(() => {
    if (!isMany || !playing || held) {
      return;
    }
    const timer = setTimeout(() => onTime(), BANNER_INTERVAL_MS);
    return () => clearTimeout(timer);
  }, [isMany, playing, held, shownId, ids]);

  useEffect(() => {
    let left = false;
    void Promise.all([AccessibilityInfo.isReduceMotionEnabled(), AccessibilityInfo.isScreenReaderEnabled()]).then(
      ([motion, reader]) => {
        if (!left) {
          setReduced(motion);
          setPlaying(!motion && !reader);
        }
      },
      // 설정을 읽지 못하면 멈춘 채로 둠. 재생을 누르면 넘어간다
      () => undefined,
    );
    const subscriptions = [
      AccessibilityInfo.addEventListener('reduceMotionChanged', (on) => {
        setReduced(on);
        if (on) {
          setPlaying(false);
        }
      }),
      AccessibilityInfo.addEventListener('screenReaderChanged', (on) => on && setPlaying(false)),
      AppState.addEventListener('change', (state) => setAway(state !== 'active')),
    ];
    return () => {
      left = true;
      subscriptions.forEach((subscription) => subscription.remove());
    };
  }, []);

  if (!isMany) {
    return (
      <View className="aspect-[2/1] w-full">
        <Slide banner={banners[0]} />
      </View>
    );
  }

  const slots = [banners[count - 1], ...banners, banners[0]];
  return (
    // 손으로 누른 것에는 초점이 가지 않으므로, 초점은 기기에 연결한 키보드로 온 것임
    <View onFocus={() => setKeyFocused(true)} onBlur={() => setKeyFocused(false)}>
      <ScrollView
        ref={track}
        horizontal
        pagingEnabled
        accessibilityLabel="배너"
        showsHorizontalScrollIndicator={false}
        overScrollMode="never"
        scrollEventThrottle={16}
        onLayout={({ nativeEvent }) => setWidth(nativeEvent.layout.width)}
        onContentSizeChange={setContentWidth}
        onScroll={({ nativeEvent }) => {
          scrolled.current = nativeEvent.contentOffset.x;
          waitToSettle();
        }}
        onTouchStart={() => {
          grab();
          setTouched(true);
        }}
        onTouchEnd={() => {
          setTouched(false);
          waitToSettle();
        }}
        // 밀기 시작하면 누름은 취소로 끝나고 끌기가 이어짐
        onTouchCancel={() => {
          setTouched(false);
          waitToSettle();
        }}
        onScrollBeginDrag={() => {
          grab();
          setDragged(true);
        }}
        onScrollEndDrag={() => {
          setDragged(false);
          waitToSettle();
        }}
        className="aspect-[2/1] w-full rounded-card"
      >
        {slots.map((banner, slot) => {
          const isShown = slot === bannerSlot(index);
          return (
            <View
              key={slot}
              // 보이지 않는 배너와 복제본에는 초점이 가지 않고 읽히지도 않음
              importantForAccessibility={isShown ? 'auto' : 'no-hide-descendants'}
              style={{ width }}
              className="h-full"
            >
              <Slide banner={banner} focusable={isShown} />
            </View>
          );
        })}
      </ScrollView>
      <View className="mt-1 flex-row items-center justify-end">
        <IconButton label="이전 배너" icon={ChevronLeft} onPress={() => turn(-1, true)} />
        <AppText
          variant="caption"
          tone="muted"
          accessibilityLiveRegion={byHand ? 'polite' : 'none'}
          className="min-w-12 text-center"
        >
          {`${index + 1} / ${count}`}
        </AppText>
        <IconButton label="다음 배너" icon={ChevronRight} onPress={() => turn(1, true)} />
        <IconButton
          label={playing ? '자동 넘김 멈춤' : '자동 넘김 재생'}
          icon={playing ? Pause : Play}
          onPress={() => setPlaying(!playing)}
        />
      </View>
    </View>
  );
}

type SlideProps = { banner: Banner; focusable?: boolean };

function Slide({ banner: { imageUrl, altText, link }, focusable = true }: SlideProps) {
  const router = useRouter();
  const path = bannerPath(link);
  const image = <Photo src={imageUrl} alt={altText} className="size-full rounded-card" />;
  return path ? (
    <Pressable
      accessibilityRole="link"
      accessibilityLabel={altText}
      focusable={focusable}
      onPress={() => router.push(path as Href)}
      className="size-full"
    >
      {/* 링크와 그림이 같은 설명을 두 번 읽지 않게 함 */}
      <View importantForAccessibility="no-hide-descendants" className="size-full">
        {image}
      </View>
    </Pressable>
  ) : (
    image
  );
}

type IconButtonProps = { label: string; icon: LucideIcon; onPress: () => void };

function IconButton({ label, icon: Icon, onPress }: IconButtonProps) {
  const colors = useColors();
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      onPress={onPress}
      className="size-12 items-center justify-center rounded-pill"
    >
      <Icon color={colors.text} size={20} />
    </Pressable>
  );
}
