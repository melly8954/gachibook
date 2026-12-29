import { act, fireEvent, render, screen } from '@testing-library/react-native';
import { Linking } from 'react-native';

import { PlaceMap } from './PlaceMap';

type WebViewProps = {
  source: { uri: string };
  onMessage: (event: { nativeEvent: { data: string } }) => void;
  onError: () => void;
  onHttpError: () => void;
  onShouldStartLoadWithRequest: (request: { url: string }) => boolean;
};

let mockWebView: WebViewProps | null = null;
jest.mock('react-native-webview', () => ({
  WebView: (props: WebViewProps) => {
    mockWebView = props;
    return null;
  },
}));

jest.mock('@/components/feedback/Toast', () => ({ useToast: () => ({ error: jest.fn() }) }));

const ADDRESS = '서울특별시 마포구 와우산로 94';
const map = () => screen.queryByLabelText('지도');
const tell = (status: string) =>
  act(() => mockWebView?.onMessage({ nativeEvent: { data: JSON.stringify({ type: 'map', status }) } }));
const place = (seen: boolean) => <PlaceMap roadAddress={ADDRESS} detailAddress="2층" seen={seen} />;
const show = (seen = true) => render(place(seen));
const expectAddressOnly = () => {
  expect(map()).toBeNull();
  expect(screen.getByText(`${ADDRESS}, 2층`)).toBeTruthy();
};

beforeEach(() => {
  mockWebView = null;
  jest.clearAllMocks();
  jest.useFakeTimers();
});
afterEach(() => {
  jest.useRealTimers();
  jest.restoreAllMocks();
});

it('화면에 들어온 뒤에 상세 주소를 뺀 주소로 웹의 지도를 연다', async () => {
  const { rerender } = await show(false);
  expect(map()).toBeTruthy();
  expect(mockWebView).toBeNull();
  await rerender(place(true));
  expect(mockWebView?.source.uri).toBe(`http://localhost:3000/embed/map?address=${encodeURIComponent(ADDRESS)}`);
});

it('다 그렸다고 알리면 10초가 지나도 남는다', async () => {
  await show();
  await tell('drawn');
  await act(() => jest.advanceTimersByTime(10_000));
  expect(map()).toBeTruthy();
});

it('10초 안에 알리지 않으면 지도 자리를 없앤다', async () => {
  await show();
  await act(() => jest.advanceTimersByTime(9_999));
  expect(map()).toBeTruthy();
  await act(() => jest.advanceTimersByTime(1));
  expectAddressOnly();
});

it.each([
  ['실패를 알리면', () => tell('failed')],
  ['열리지 않으면', () => act(() => mockWebView?.onError())],
  ['오류 응답이면', () => act(() => mockWebView?.onHttpError())],
])('%s 지도 자리를 없애고 주소만 보인다', async (_, fail) => {
  await show();
  await fail();
  expectAddressOnly();
});

it('상세 주소를 뺀 주소로 카카오맵을 연다', async () => {
  const openURL = jest.spyOn(Linking, 'openURL').mockResolvedValue(undefined);
  await show();
  await fireEvent.press(screen.getByRole('button', { name: '길찾기' }));
  expect(openURL).toHaveBeenCalledWith(`https://map.kakao.com/link/search/${encodeURIComponent(ADDRESS)}`);
});

it('지도 안의 바깥 링크는 휴대폰 브라우저로 연다', async () => {
  const openURL = jest.spyOn(Linking, 'openURL').mockResolvedValue(undefined);
  await show();
  const start = (url: string) => mockWebView?.onShouldStartLoadWithRequest({ url });
  expect(start(mockWebView!.source.uri)).toBe(true);
  expect(openURL).not.toHaveBeenCalled();
  expect(start('https://map.kakao.com/?q=1')).toBe(false);
  expect(openURL).toHaveBeenCalledWith('https://map.kakao.com/?q=1');
  expect(start('intent://map#Intent;end')).toBe(false);
  expect(openURL).toHaveBeenCalledTimes(1);
});
