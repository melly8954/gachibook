import { useCallback, useRef, useState } from 'react';
import type { LayoutChangeEvent, NativeScrollEvent, NativeSyntheticEvent } from 'react-native';

/** 스크롤 화면 안의 한 부분이 화면에 들어왔는지. 한 번 들어오면 계속 참이다. 부분은 스크롤 내용의 바로 아래에 둔다 */
export function useSeen() {
  const [seen, setSeen] = useState(false);
  const place = useRef({ top: Infinity, scrolled: 0, height: 0 });
  const update = useCallback((changes: Partial<typeof place.current>) => {
    Object.assign(place.current, changes);
    const { top, scrolled, height } = place.current;
    if (height > 0 && top < scrolled + height) {
      setSeen(true);
    }
  }, []);
  return {
    seen,
    scrollProps: {
      scrollEventThrottle: 100,
      onLayout: ({ nativeEvent }: LayoutChangeEvent) => update({ height: nativeEvent.layout.height }),
      onScroll: ({ nativeEvent }: NativeSyntheticEvent<NativeScrollEvent>) =>
        update({ scrolled: nativeEvent.contentOffset.y }),
    },
    onTargetLayout: ({ nativeEvent }: LayoutChangeEvent) => update({ top: nativeEvent.layout.y }),
  };
}
