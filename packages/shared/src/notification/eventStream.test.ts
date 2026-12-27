import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { ApiClientError } from '../api/parseResponse';

import { openNotificationStream } from './eventStream';

const encoder = new TextEncoder();
const CONNECTED = 'event:connected\ndata:{"count":2}\n\n';
const CLOSED = 'event:closed\ndata:\n\n';
const arrived = (message: string) => `event:notification\ndata:{"id":7,"message":"${message}","count":3}\n\n`;

/** 테스트가 조각을 밀어 넣는 연결 하나 */
type Connection = { signal: AbortSignal; push: (part: string | Uint8Array) => void; drop: () => void };

let connections: Connection[];
let answers: (() => Response)[];
const connect = vi.fn(async (signal: AbortSignal) => {
  const answer = answers.shift();
  if (answer) {
    return answer();
  }
  let controller!: ReadableStreamDefaultController<Uint8Array>;
  const body = new ReadableStream<Uint8Array>({ start: (started) => void (controller = started) });
  connections.push({
    signal,
    push: (part) => controller.enqueue(typeof part === 'string' ? encoder.encode(part) : part),
    drop: () => controller.close(),
  });
  return new Response(body, { status: 200 });
});
const refresh = vi.fn(async () => undefined);
const onConnected = vi.fn();
const onNotification = vi.fn();
const onEnd = vi.fn();
let close: () => void;

const open = () => (close = openNotificationStream({ connect, refresh, onConnected, onNotification, onEnd }));
const at = (index: number) => connections[index]!;
const settle = () => vi.advanceTimersByTimeAsync(0);
const status = (code: number) => () => new Response(null, { status: code });

beforeEach(() => {
  vi.useFakeTimers();
  vi.clearAllMocks();
  connections = [];
  answers = [];
});

afterEach(() => {
  close();
  vi.useRealTimers();
});

it('나뉘어 온 줄과 글자를 이어 붙이고 빈 줄과 주석은 넘긴다', async () => {
  open();
  await settle();
  at(0).push(':\n\n:\n');
  at(0).push('event:conn');
  at(0).push('ected\r');
  at(0).push('\ndata: {"count"');
  at(0).push(':2}\n');
  await settle();
  expect(onConnected).not.toHaveBeenCalled();
  at(0).push('\n\n\n');
  await settle();
  expect(onConnected).toHaveBeenCalledExactlyOnceWith(2);

  const bytes = encoder.encode(arrived('확정됐어요'));
  // 한글 한 글자의 가운데에서 나뉨
  const middle = encoder.encode('event:notification\ndata:{"id":7,"message":"').length + 1;
  at(0).push(bytes.slice(0, middle));
  at(0).push(bytes.slice(middle));
  await settle();
  expect(onNotification).toHaveBeenCalledExactlyOnceWith({ id: 7, message: '확정됐어요', count: 3 });
});

it('45초 동안 아무것도 오지 않으면 끊고 다시 연결한다', async () => {
  open();
  await settle();
  at(0).push(CONNECTED);
  await vi.advanceTimersByTimeAsync(44_000);
  at(0).push(':\n\n');
  await vi.advanceTimersByTimeAsync(44_000);
  expect(at(0).signal.aborted).toBe(false);
  await vi.advanceTimersByTimeAsync(1_000);
  expect(at(0).signal.aborted).toBe(true);
  await vi.advanceTimersByTimeAsync(1_000);
  expect(connections).toHaveLength(2);
});

it('다시 연결하는 간격은 1초부터 두 배씩 늘어 30초에서 멈추고, 연결되면 1초로 돌아간다', async () => {
  answers = Array.from({ length: 7 }, () => status(502));
  open();
  await settle();
  for (const [index, seconds] of [1, 2, 4, 8, 16, 30, 30].entries()) {
    expect(connect).toHaveBeenCalledTimes(index + 1);
    await vi.advanceTimersByTimeAsync(seconds * 1_000 - 1);
    expect(connect).toHaveBeenCalledTimes(index + 1);
    await vi.advanceTimersByTimeAsync(1);
  }
  expect(connections).toHaveLength(1);
  at(0).push(CONNECTED);
  await settle();
  at(0).drop();
  await vi.advanceTimersByTimeAsync(1_000);
  expect(connections).toHaveLength(2);
});

it('401이면 한 번 갱신하고 바로 다시 연결한다', async () => {
  answers = [status(401)];
  open();
  await settle();
  expect(refresh).toHaveBeenCalledTimes(1);
  expect(connections).toHaveLength(1);

  // 10분 뒤 접근 토큰이 끝나 다시 401이면 그때도 갱신함
  at(0).push(CONNECTED);
  await settle();
  answers = [status(401)];
  at(0).drop();
  await vi.advanceTimersByTimeAsync(1_000);
  expect(refresh).toHaveBeenCalledTimes(2);
  expect(connections).toHaveLength(2);
  expect(onEnd).not.toHaveBeenCalled();
});

it('갱신한 뒤에도 401이면 로그인이 끝난 것으로 보고 멈춘다', async () => {
  answers = [status(401), status(401)];
  open();
  await vi.advanceTimersByTimeAsync(120_000);
  expect(refresh).toHaveBeenCalledTimes(1);
  expect(connect).toHaveBeenCalledTimes(2);
  expect(onEnd).toHaveBeenCalledTimes(1);
});

it('갱신이 401이면 멈추고, 연결 문제로 실패하면 기다렸다가 다시 한다', async () => {
  answers = [status(401), status(401)];
  refresh.mockRejectedValueOnce(new TypeError('network')).mockRejectedValueOnce(new ApiClientError(401, null));
  open();
  await settle();
  expect(onEnd).not.toHaveBeenCalled();
  await vi.advanceTimersByTimeAsync(1_000);
  expect(refresh).toHaveBeenCalledTimes(2);
  expect(onEnd).toHaveBeenCalledTimes(1);
});

it('closed를 받으면 다시 연결하지 않는다', async () => {
  open();
  await settle();
  at(0).push(CONNECTED + CLOSED);
  await vi.advanceTimersByTimeAsync(120_000);
  expect(onEnd).toHaveBeenCalledTimes(1);
  expect(connect).toHaveBeenCalledTimes(1);
});

it('화면이 닫으면 바로 끊고 아무것도 알리지 않는다', async () => {
  open();
  await settle();
  close();
  expect(at(0).signal.aborted).toBe(true);
  at(0).push(CONNECTED);
  await vi.advanceTimersByTimeAsync(120_000);
  expect(connect).toHaveBeenCalledTimes(1);
  expect(onConnected).not.toHaveBeenCalled();
  expect(onEnd).not.toHaveBeenCalled();
});
