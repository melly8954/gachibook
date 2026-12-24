import { CalendarDays, House, Search, UserRound } from 'lucide-react';

/** 손님 화면의 탭 4개 (ui-design 6장). 휴대폰 폭의 하단 탭과 넓은 화면의 상단 메뉴가 함께 쓴다 */
export const CUSTOMER_TABS = [
  { href: '/', label: '홈', icon: House },
  // TODO: 경로 확정 (specs/007-program-search)
  { href: '/programs', label: '검색', icon: Search },
  // TODO: 경로 확정 (specs/008-booking)
  { href: '/bookings', label: '내 예약', icon: CalendarDays },
  // TODO: 경로 확정 (specs/004-member-account)
  { href: '/me', label: '내 정보', icon: UserRound },
];

export const isTabPath = (pathname: string) => CUSTOMER_TABS.some((tab) => tab.href === pathname);

export const isInTab = (pathname: string, href: string) =>
  pathname === href || (href !== '/' && pathname.startsWith(`${href}/`));
