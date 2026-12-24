import { describe, expect, it } from 'vitest';

import { loginUrl, safeNextPath } from './nextPath';

describe('safeNextPath', () => {
  it.each([
    ['customer', '/programs/12/book?scheduleId=5&people=2'],
    ['host', '/host/programs?page=2'],
    ['host', '/host'],
    ['admin', '/admin/operators#top'],
  ] as const)('%s 영역의 %s는 받아들인다', (area, path) => {
    expect(safeNextPath(path, area)).toBe(path);
  });

  it.each([
    'https://evil.example/',
    '//evil.example/',
    '/\\evil.example/',
    '/\t/evil.example/',
    '/.//evil.example/',
    'javascript:alert(1)',
    'programs/12',
    '',
    null,
  ])('외부로 나갈 수 있는 %j는 영역 첫 화면으로 보낸다', (path) => {
    expect(safeNextPath(path, 'customer')).toBe('/');
    expect(safeNextPath(path, 'admin')).toBe('/admin');
  });

  it.each([
    ['customer', '/admin/operators', '/'],
    ['customer', '/host', '/'],
    ['host', '/admin', '/host'],
    ['host', '/bookings/12', '/host'],
    ['admin', '/host/programs', '/admin'],
    ['admin', '/admin/../host', '/admin'],
    ['admin', '/administrator', '/admin'],
  ] as const)('%s 영역에서 다른 영역 %s는 %s로 보낸다', (area, path, home) => {
    expect(safeNextPath(path, area)).toBe(home);
  });

  it('로그인 화면으로는 되돌아가지 않는다', () => {
    expect(safeNextPath('/admin/login?next=%2Fadmin', 'admin')).toBe('/admin');
  });
});

it('로그인 주소에 원래 경로를 담는다', () => {
  expect(loginUrl('/programs/12/book?scheduleId=5&people=2')).toBe(
    '/login?next=%2Fprograms%2F12%2Fbook%3FscheduleId%3D5%26people%3D2',
  );
  expect(loginUrl('/host/programs')).toBe('/host/login?next=%2Fhost%2Fprograms');
});

it('로그인 단계 중인 화면에서 다시 로그인해도 처음 가려던 화면을 유지한다', () => {
  expect(loginUrl('/admin/account?next=%2Fadmin%2Foperators')).toBe('/admin/login?next=%2Fadmin%2Foperators');
});
