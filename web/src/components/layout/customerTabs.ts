import { CalendarDays, House, Search, UserRound } from 'lucide-react';

import { BOOKINGS_PATH } from '@/lib/booking/bookings';
import { PROGRAMS_PATH } from '@/lib/program/programs';

/** 휴대폰 폭의 하단 탭 (ui-design 6장) */
export const CUSTOMER_TABS = [
  { href: '/', label: '홈', icon: House },
  { href: PROGRAMS_PATH, label: '검색', icon: Search },
  { href: BOOKINGS_PATH, label: '내 예약', icon: CalendarDays },
  { href: '/me', label: '내 정보', icon: UserRound },
];

/** 넓은 화면의 상단 메뉴 (ui-design 6장) */
export const CUSTOMER_MENU = [
  { href: '/', label: '홈' },
  { href: PROGRAMS_PATH, label: '프로그램' },
];

export const SETTINGS_PATH = '/settings';

export const isTabPath = (pathname: string) => CUSTOMER_TABS.some((tab) => tab.href === pathname);

/** 그 메뉴의 화면이거나 그 아래의 화면인지 */
export const isInMenu = (pathname: string, href: string) =>
  pathname === href || (href !== '/' && pathname.startsWith(`${href}/`));
