import { useRouter } from 'next/navigation';
import { useCallback, useEffect, useRef, useState } from 'react';

import { useUnsavedInput } from '@/lib/api/ApiProvider';
import { useArea } from '@/lib/area/AreaProvider';

/** 지금 화면의 이탈 경고. 이동을 맡았으면 true를 돌려준다 */
const guards = new Set<(url: URL) => boolean>();

/** 화면 밖의 부품이 코드로 옮길 때 쓰는 함수. 링크를 누른 것처럼 이탈 경고를 거친다 */
export function useGuardedPush() {
  const router = useRouter();
  return useCallback(
    (path: string) => {
      const url = new URL(path, window.location.origin);
      if (![...guards].some((guard) => guard(url))) {
        router.push(path);
      }
    },
    [router],
  );
}

/**
 * 저장하지 않은 입력이 있을 때 화면을 떠나는 것을 막고 묻는다 (001 FR-012)
 *
 * 링크, 뒤로 가기, 새로고침과 창 닫기를 막는다. 코드에서 부르는 `router.push`는 막지 않으므로 필요하면 `useGuardedPush`를 쓴다.
 * 로그인이 끝났을 때의 이동은 ApiProvider가 막는다.
 */
export function useLeaveGuard(dirty: boolean) {
  const router = useRouter();
  const { home } = useArea();
  useUnsavedInput(dirty);
  const [asking, setAsking] = useState(false);
  const leave = useRef<() => void>(() => undefined);
  const state = useRef({ dirty, leaving: false, hasExtraEntry: false });

  useEffect(() => {
    const current = state.current;
    current.dirty = dirty;
    // 뒤로 가기는 막을 수 없으므로, 같은 주소의 기록을 하나 더 쌓아 첫 번째 뒤로 가기가 이 화면에 머물게 함
    if (dirty && !current.hasExtraEntry) {
      window.history.pushState(null, '', window.location.href);
      current.hasExtraEntry = true;
    }
  }, [dirty]);

  useEffect(() => {
    const current = state.current;

    const ask = (go: () => void) => {
      leave.current = () => {
        current.leaving = true;
        go();
      };
      setAsking(true);
    };

    const onBeforeUnload = (event: BeforeUnloadEvent) => {
      if (current.dirty && !current.leaving) {
        event.preventDefault();
      }
    };

    // 쌓아 둔 기록에서 막 돌아온 때에만 부름. 앱이나 공유 링크로 바로 열린 화면은 기록이 이 화면과 쌓아 둔 것
    // 둘뿐이라, 더 뒤로 가도 움직이지 않으므로 첫 화면으로 보냄
    const goBack = () => {
      if (window.history.length > 2) {
        window.history.back();
      } else {
        // popstate 안에서 바로 옮기면 뒤이어 도는 Next.js의 화면 복원이 이동을 덮음
        setTimeout(() => router.replace(home));
      }
    };

    const onPopState = () => {
      if (!current.hasExtraEntry || current.leaving) {
        return;
      }
      current.hasExtraEntry = false;
      if (current.dirty) {
        ask(goBack);
      } else {
        // 저장을 마친 뒤에는 쌓아 둔 기록을 건너뜀
        current.leaving = true;
        goBack();
      }
    };

    const guard = (url: URL) => {
      const { origin, pathname, search } = window.location;
      const samePage = url.origin === origin && url.pathname === pathname && url.search === search;
      if (samePage || (!current.dirty && !current.hasExtraEntry)) {
        return false;
      }
      const go = () => {
        if (url.origin !== origin) {
          window.location.assign(url);
        } else if (current.hasExtraEntry) {
          // 쌓아 둔 기록을 새 화면으로 바꿔, 돌아올 때 뒤로 가기를 두 번 누르지 않게 함
          router.replace(url.pathname + url.search + url.hash);
        } else {
          router.push(url.pathname + url.search + url.hash);
        }
      };
      if (current.dirty) {
        ask(go);
      } else {
        go();
      }
      return true;
    };

    const onClick = (event: MouseEvent) => {
      const link = event.target instanceof Element ? event.target.closest('a') : null;
      const newTab = event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey;
      if (!link?.href || newTab || link.hasAttribute('download') || (link.target && link.target !== '_self')) {
        return;
      }
      if (guard(new URL(link.href))) {
        event.preventDefault();
        event.stopPropagation();
      }
    };

    guards.add(guard);
    window.addEventListener('beforeunload', onBeforeUnload);
    window.addEventListener('popstate', onPopState);
    document.addEventListener('click', onClick, { capture: true });
    return () => {
      guards.delete(guard);
      window.removeEventListener('beforeunload', onBeforeUnload);
      window.removeEventListener('popstate', onPopState);
      document.removeEventListener('click', onClick, { capture: true });
    };
  }, [router, home]);

  const confirm = useCallback((go: () => void) => {
    if (state.current.dirty) {
      leave.current = go;
      setAsking(true);
    } else {
      go();
    }
  }, []);

  /** 저장을 마치고 이 화면의 기록을 다른 화면으로 바꾼다. 뒤로 가기가 다 쓴 양식으로 돌아오지 않는다 */
  const replaceWith = useCallback(
    (url: string) => {
      const current = state.current;
      current.leaving = true;
      if (!current.hasExtraEntry) {
        router.replace(url);
        return;
      }
      current.hasExtraEntry = false;
      window.addEventListener('popstate', () => router.replace(url), { once: true });
      window.history.back();
    },
    [router],
  );

  return {
    asking,
    replaceWith,
    /** 화면을 떠나지 않고 입력만 버리는 일을 하기 전에 묻는다 */
    confirm,
    stay: () => {
      setAsking(false);
      const current = state.current;
      if (!current.hasExtraEntry) {
        window.history.pushState(null, '', window.location.href);
        current.hasExtraEntry = true;
      }
    },
    leave: () => {
      setAsking(false);
      leave.current();
    },
  };
}
