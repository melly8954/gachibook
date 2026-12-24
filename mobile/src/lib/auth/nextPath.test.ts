import { loginHref, safeNextPath } from './nextPath';

it.each(['/programs/12/book?scheduleId=5&people=2', '/bookings', '/me#theme', '/hosts/3'])(
  '앱 화면 %s는 받아들인다',
  (path) => {
    expect(safeNextPath(path)).toBe(path);
  },
);

it.each([
  'https://evil.example/',
  '//evil.example/',
  '/\\evil.example/',
  '/\t/evil.example/',
  '/.//evil.example/',
  'javascript:alert(1)',
  'programs/12',
  '/host/programs',
  '/admin',
  '/programs/../admin',
  '/%2e%2e/admin',
  '/login?next=%2F',
  '',
  null,
])('돌아갈 수 없는 %j는 첫 화면으로 보낸다', (path) => {
  expect(safeNextPath(path)).toBe('/');
});

it('로그인 화면 경로에 원래 경로를 담는다', () => {
  expect(loginHref('/programs/12/book?scheduleId=5&people=2')).toBe(
    '/login?next=%2Fprograms%2F12%2Fbook%3FscheduleId%3D5%26people%3D2',
  );
});
