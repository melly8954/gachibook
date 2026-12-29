import { useSyncExternalStore } from 'react';

const subscribe = () => () => {};

/** 서버가 그린 화면에 스크립트가 연결됐는지. 그 전에 입력한 글자는 연결되면서 지워진다 */
export const useIsReady = () =>
  useSyncExternalStore(
    subscribe,
    () => true,
    () => false,
  );
