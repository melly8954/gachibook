export type Area = 'customer' | 'host' | 'admin';

/** 영역마다의 경로와 이름 (001 web-routes 1장) */
export const AREAS = {
  customer: { name: '가치북', home: '/', homeLabel: '홈으로', login: '/login' },
  host: { name: '가치북 호스트 센터', home: '/host', homeLabel: '첫 화면으로', login: '/host/login' },
  admin: { name: '가치북 관리자 콘솔', home: '/admin', homeLabel: '대시보드로', login: '/admin/login' },
} as const satisfies Record<Area, { name: string; home: string; homeLabel: string; login: string }>;

export function areaOf(pathname: string): Area {
  for (const area of ['host', 'admin'] as const) {
    if (pathname === AREAS[area].home || pathname.startsWith(`${AREAS[area].home}/`)) {
      return area;
    }
  }
  return 'customer';
}
