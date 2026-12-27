import { CalendarDays, House, Search, UserRound } from 'lucide-react';

import { BOOKINGS_PATH } from '@/lib/booking/bookings';

/** 손님 화면의 탭 4개 (ui-design 6장). 휴대폰 폭의 하단 탭과 넓은 화면의 상단 메뉴가 함께 쓴다 */
export const CUSTOMER_TABS = [
  { href: '/', label: '홈', icon: House },
  { href: '/programs', label: '검색', icon: Search },
  { href: BOOKINGS_PATH, label: '내 예약', icon: CalendarDays },
  { href: '/me', label: '내 정보', icon: UserRound },
];

export const SETTINGS_PATH = '/settings';

export const isTabPath = (pathname: string) => CUSTOMER_TABS.some((tab) => tab.href === pathname);

export const isInTab = (pathname: string, href: string) =>
  pathname === href || (href !== '/' && pathname.startsWith(`${href}/`));
