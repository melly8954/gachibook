import type { components } from '@gachibook/api-types';
import * as SecureStore from 'expo-secure-store';

export type LoginTokens = components['schemas']['LoginTokens'];

const KEY = 'memberTokens';

/** 기기에서 아직 읽지 않았으면 undefined */
let tokens: LoginTokens | null | undefined;
let writing: Promise<void> = Promise.resolve();

/** 회원의 로그인 토큰. 로그인 전이면 null이다. 휴대폰의 암호화 저장소에만 남긴다 (004 research R1) */
export async function readTokens(): Promise<LoginTokens | null> {
  if (tokens === undefined) {
    // 앱을 다시 깔거나 기기를 옮기면 풀 수 없는 값이 남아 있을 수 있음
    const stored = await SecureStore.getItemAsync(KEY).catch(() => null);
    // 읽는 동안 로그인했으면 그 값을 씀
    if (tokens === undefined) {
      tokens = stored === null ? null : (JSON.parse(stored) as LoginTokens);
    }
  }
  return tokens;
}

export async function saveTokens(next: LoginTokens): Promise<void> {
  tokens = next;
  // 저장하지 못해도 이미 로그인했으므로 앱을 끌 때까지는 그대로 씀
  await write(() => SecureStore.setItemAsync(KEY, JSON.stringify(next))).catch((error: unknown) => console.warn(error));
}

export async function clearTokens(): Promise<void> {
  tokens = null;
  await write(() => SecureStore.deleteItemAsync(KEY));
}

/** 갱신과 로그아웃이 겹쳐도 부른 순서대로 남게 한다 */
function write(change: () => Promise<void>): Promise<void> {
  const done = writing.then(change);
  writing = done.catch(() => undefined);
  return done;
}
