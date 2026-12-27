import type { components } from '@gachibook/api-types';

import { errorKind } from '../api/errorKind';

type NotificationItem = components['schemas']['NotificationItem'];

/** 스트림으로 온 새 알림. `count`는 그 알림함의 안 읽은 수다 */
export type ArrivedNotification = NotificationItem & { count: number };

type StreamOptions = {
  /** 스트림을 여는 요청. 웹과 앱의 `fetch`가 달라 화면이 넘긴다 */
  connect: (signal: AbortSignal) => Promise<Response>;
  /** 로그인을 연장하지 않는 접근 토큰 갱신 */
  refresh: () => Promise<void>;
  onConnected: (count: number) => void;
  onNotification: (notification: ArrivedNotification) => void;
  /** 로그인이 끝나 연결을 그만둠. 다시 로그인한 것이 확인되면 화면이 새로 연다 */
  onEnd: () => void;
};

/** 서버는 15초마다 빈 줄을 보내므로 이만큼 조용하면 끊긴 것이다 */
const SILENCE_MS = 45_000;
const FIRST_RETRY_MS = 1_000;
const MAX_RETRY_MS = 30_000;

type Result = 'lost' | 'unauthorized' | 'ended';

/** 새 알림을 바로 받는 연결. 끊기면 스스로 다시 잇고, 닫는 함수를 돌려준다 (009 notification-api 2장) */
export function openNotificationStream(options: StreamOptions): () => void {
  const closing = new AbortController();
  void keepConnected(options, closing.signal);
  return () => closing.abort();
}

async function keepConnected(options: StreamOptions, closed: AbortSignal): Promise<void> {
  let retryMs = FIRST_RETRY_MS;
  let refreshed = false;
  while (!closed.aborted) {
    let result = await readOnce(options, closed, () => {
      retryMs = FIRST_RETRY_MS;
      refreshed = false;
    });
    if (closed.aborted) {
      return;
    }
    if (result === 'unauthorized') {
      result = refreshed ? 'ended' : await refresh(options);
      if (closed.aborted) {
        return;
      }
      if (result === 'unauthorized') {
        refreshed = true;
        continue;
      }
    }
    if (result === 'ended') {
      options.onEnd();
      return;
    }
    await wait(retryMs, closed);
    retryMs = Math.min(retryMs * 2, MAX_RETRY_MS);
  }
}

/** 갱신했으면 바로 다시 이을 수 있게 'unauthorized'를 그대로 돌려준다 */
async function refresh(options: StreamOptions): Promise<Result> {
  try {
    await options.refresh();
    return 'unauthorized';
  } catch (error) {
    return errorKind(error) === 'login' ? 'ended' : 'lost';
  }
}

async function readOnce(options: StreamOptions, closed: AbortSignal, onAlive: () => void): Promise<Result> {
  const connection = new AbortController();
  const abort = () => connection.abort();
  closed.addEventListener('abort', abort);
  let silence = setTimeout(abort, SILENCE_MS);
  // fetch가 중단을 바로 알리지 않는 환경에서도 기다림을 끝냄
  const aborted = new Promise<never>((_, reject) => {
    connection.signal.addEventListener('abort', () => reject(new Error('aborted')));
  });
  aborted.catch(() => undefined);
  try {
    const response = await Promise.race([options.connect(connection.signal), aborted]);
    if (response.status === 401) {
      return 'unauthorized';
    }
    // 호스트를 그만둔 회원처럼 권한이 없으면 다시 이어도 같음
    if (response.status === 403) {
      return 'ended';
    }
    if (!response.ok || !response.body) {
      return 'lost';
    }
    let ended = false;
    const parse = createEventParser((name, data) => {
      if (name === 'connected') {
        onAlive();
        options.onConnected((JSON.parse(data) as { count: number }).count);
      } else if (name === 'notification') {
        options.onNotification(JSON.parse(data) as ArrivedNotification);
      } else if (name === 'closed') {
        ended = true;
      }
    });
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    while (!ended) {
      const { done, value } = await Promise.race([reader.read(), aborted]);
      if (done) {
        return 'lost';
      }
      clearTimeout(silence);
      silence = setTimeout(abort, SILENCE_MS);
      parse(decoder.decode(value, { stream: true }));
    }
    return 'ended';
  } catch {
    return 'lost';
  } finally {
    clearTimeout(silence);
    closed.removeEventListener('abort', abort);
    connection.abort();
  }
}

/** `text/event-stream`의 조각을 이어 붙여 이벤트로 나눈다 */
function createEventParser(onEvent: (name: string, data: string) => void): (chunk: string) => void {
  let rest = '';
  let name = '';
  let data: string[] = [];
  return (chunk) => {
    const lines = (rest + chunk).split(/\r?\n/);
    rest = lines.pop() ?? '';
    for (const line of lines) {
      if (line === '') {
        if (name) {
          onEvent(name, data.join('\n'));
        }
        name = '';
        data = [];
        continue;
      }
      const [, field, value = ''] = /^([^:]*):? ?(.*)$/.exec(line) ?? [];
      if (field === 'event') {
        name = value;
      } else if (field === 'data') {
        data.push(value);
      }
    }
  };
}

function wait(ms: number, closed: AbortSignal): Promise<void> {
  return new Promise((resolve) => {
    const finish = () => {
      clearTimeout(timer);
      closed.removeEventListener('abort', finish);
      resolve();
    };
    const timer = setTimeout(finish, ms);
    closed.addEventListener('abort', finish);
  });
}
