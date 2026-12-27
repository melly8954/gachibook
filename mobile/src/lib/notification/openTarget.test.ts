import { openTarget } from './openTarget';

it('손님 화면은 앱에서 연다', () => {
  expect(openTarget('/bookings/77', 5)).toEqual({ kind: 'app', path: '/bookings/77' });
  expect(openTarget('/hosting', 5)).toEqual({ kind: 'app', path: '/hosting' });
});

it.each([
  ['/host/bookings/77', 'http://localhost:3000/host/bookings/77#notification=5'],
  ['/host', 'http://localhost:3000/host#notification=5'],
  ['/host/notices?open=3', 'http://localhost:3000/host/notices?open=3#notification=5'],
  ['/me/host-application', 'http://localhost:3000/me/host-application#notification=5'],
])('앱에 없는 %s은 웹에서 연다', (path, url) => {
  expect(openTarget(path, 5)).toEqual({ kind: 'web', url });
});

it.each(['', 'bookings/77', 'https://evil.example/host', '//evil.example', '/\\evil.example', undefined, 7])(
  '앱의 경로가 아닌 %p은 열지 않는다',
  (path) => {
    expect(openTarget(path, 5)).toBeNull();
  },
);
