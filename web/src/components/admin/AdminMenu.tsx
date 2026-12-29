import {
  BriefcaseBusiness,
  CalendarCheck,
  ClipboardCheck,
  Coins,
  FileText,
  History,
  Image as ImageIcon,
  KeyRound,
  LayoutDashboard,
  LayoutGrid,
  Megaphone,
  PanelsTopLeft,
  Star,
  Store,
  Tag,
  Users,
  Wrench,
} from 'lucide-react';

import type { MenuGroup } from '@/components/layout/ManageFrame';
import type { MyAccount } from '@/lib/admin/session';

import { HostReviewCount } from './HostReviewCount';

type GroupKey = MyAccount['menuGroups'][number];

// 묶음의 순서는 ui-design 6장을 따름. 항목은 그 화면을 만드는 spec이 더함
const GROUPS: (MenuGroup & { key: GroupKey })[] = [
  {
    key: 'BACKOFFICE',
    label: '백오피스',
    icon: BriefcaseBusiness,
    count: <HostReviewCount />,
    items: [
      { href: '/admin/host-reviews', label: '입점 신청', icon: ClipboardCheck, count: <HostReviewCount /> },
      { href: '/admin/hosts', label: '호스트', icon: Store },
      { href: '/admin/members', label: '회원', icon: Users },
      { href: '/admin/programs', label: '프로그램', icon: LayoutGrid },
      { href: '/admin/bookings', label: '예약', icon: CalendarCheck },
    ],
  },
  {
    key: 'CMS',
    label: 'CMS',
    icon: PanelsTopLeft,
    items: [
      { href: '/admin/categories', label: '카테고리', icon: Tag },
      { href: '/admin/banners', label: '배너', icon: ImageIcon },
      { href: '/admin/recommended-programs', label: '추천 프로그램', icon: Star },
      { href: '/admin/notices', label: '공지', icon: Megaphone },
      { href: '/admin/terms', label: '약관', icon: FileText },
      { href: '/admin/price-ranges', label: '가격 구간', icon: Coins },
    ],
  },
  {
    key: 'SYSTEM',
    label: '시스템',
    icon: Wrench,
    items: [
      { href: '/admin/operators', label: '운영자 계정', icon: KeyRound },
      { href: '/admin/audit-logs', label: '운영 기록', icon: History },
    ],
  },
];

/**
 * 관리자 콘솔의 왼쪽 메뉴
 *
 * 메뉴를 숨기는 것은 편의용이고 권한은 서버가 API마다 확인한다.
 */
export function adminMenu(menuGroups: GroupKey[]): MenuGroup[] {
  // 002 FR-003: 역할에 허용된 메뉴만 보이고, 항목이 없는 묶음은 숨김
  const allowed = GROUPS.filter(({ key, items }) => menuGroups.includes(key) && items.length > 0);
  return [{ items: [{ href: '/admin', label: '대시보드', icon: LayoutDashboard }] }, ...allowed];
}
