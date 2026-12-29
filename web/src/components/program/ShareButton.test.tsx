import { act, cleanup, fireEvent, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

let isTouch: boolean;
let writeText: ReturnType<typeof vi.fn>;
const openWindow = vi.fn();
const sendScrap = vi.fn();

beforeEach(() => {
  isTouch = false;
  writeText = vi.fn(async () => undefined);
  openWindow.mockClear();
  sendScrap.mockClear();
  vi.stubGlobal('matchMedia', () => ({ matches: isTouch }));
  vi.stubGlobal('open', openWindow);
});

afterEach(() => {
  cleanup();
  document.head.replaceChildren();
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
  vi.resetModules();
});

/** 카카오 키는 모듈을 읽을 때 정해지므로 테스트마다 새로 읽는다 */
async function show({ key = '', share }: { key?: string; share?: (data: ShareData) => Promise<void> } = {}) {
  vi.stubEnv('NEXT_PUBLIC_KAKAO_MAP_KEY', key);
  vi.stubGlobal('navigator', { clipboard: { writeText }, share });
  vi.resetModules();
  const { ShareButton } = await import('./ShareButton');
  const { renderInArea } = await import('@/lib/testing');
  renderInArea('customer', <ShareButton programId={12} title="도자기" />);
  await press('공유');
}
const press = (name: string) => act(async () => void fireEvent.click(screen.getByRole('button', { name })));
const places = () => screen.queryAllByRole('listitem').map(({ textContent }) => textContent);
const url = () => `${window.location.origin}/programs/12`;

it('PC는 보낼 곳을 고르는 창을 열고, 카카오 키가 없으면 카카오톡을 두지 않는다', async () => {
  await show({ share: vi.fn() });
  expect(places()).toEqual(['인스타그램', '링크 복사']);
  fireEvent.keyDown(screen.getByRole('button', { name: '링크 복사' }), { key: 'Escape' });
  expect(places()).toEqual([]);
});

it('링크를 복사하고 창을 닫는다', async () => {
  await show();
  await press('링크 복사');
  expect(writeText).toHaveBeenCalledWith(url());
  expect(screen.getByText('링크를 복사했어요.')).toBeTruthy();
  expect(places()).toEqual([]);
});

it('복사하지 못하면 방법을 알리고, 인스타그램도 열지 않는다', async () => {
  writeText.mockRejectedValue(new Error('막힘'));
  await show();
  await press('인스타그램');
  expect(screen.getByText('링크를 복사하지 못했어요. 주소창의 주소를 복사해 주세요.')).toBeTruthy();
  expect(openWindow).not.toHaveBeenCalled();
  expect(places()).toHaveLength(2);
});

it('인스타그램은 링크를 복사한 뒤 새 탭으로 연다', async () => {
  await show();
  await press('인스타그램');
  expect(writeText).toHaveBeenCalledWith(url());
  expect(openWindow).toHaveBeenCalledWith('https://www.instagram.com/', '_blank', 'noopener');
});

it('카카오톡에는 주소만 넘긴다', async () => {
  await show({ key: 'test' });
  expect(places()).toEqual(['카카오톡', '인스타그램', '링크 복사']);
  const init = vi.fn();
  vi.stubGlobal('Kakao', { init, isInitialized: () => false, Share: { sendScrap } });
  await act(async () => void document.head.querySelector('script')!.dispatchEvent(new Event('load')));
  await press('카카오톡');
  expect(init).toHaveBeenCalledWith('test');
  expect(sendScrap).toHaveBeenCalledWith({ requestUrl: url() });
});

it('카카오톡을 불러오지 못하면 알리고 창을 그대로 둔다', async () => {
  await show({ key: 'test' });
  await act(async () => void document.head.querySelector('script')!.dispatchEvent(new Event('error')));
  fireEvent.click(screen.getByRole('button', { name: '카카오톡' }));
  await act(async () => void document.head.querySelector('script')!.dispatchEvent(new Event('error')));
  expect(screen.getByText(/카카오톡 공유를 열지 못했어요/)).toBeTruthy();
  expect(places()).toHaveLength(3);
});

it('휴대폰은 기기 공유 창을 열고, 그냥 닫은 것은 실패로 다루지 않는다', async () => {
  isTouch = true;
  const share = vi.fn(async () => {
    throw new DOMException('닫음', 'AbortError');
  });
  await show({ share });
  expect(share).toHaveBeenCalledWith({ title: '도자기', url: url() });
  expect(places()).toEqual([]);
});

it('휴대폰에서 기기 공유 창을 쓸 수 없으면 PC와 같은 창을 연다', async () => {
  isTouch = true;
  await show();
  expect(places()).toHaveLength(2);
});
