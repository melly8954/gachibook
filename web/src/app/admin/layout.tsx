import '../globals.css';

import type { Metadata } from 'next';

import { AreaProviders } from '@/components/layout/AreaProviders';
import { ManageFrame, type MenuGroup } from '@/components/layout/ManageFrame';

export const metadata: Metadata = { title: '관리자 콘솔' };

// 묶음은 백오피스, CMS, 시스템 순서로 이어 붙인다 (ui-design 6장)
const MENU: MenuGroup[] = [{ items: [{ href: '/admin', label: '대시보드' }] }];

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body className="bg-background font-sans text-admin-body text-text">
        <AreaProviders area="admin">
          <ManageFrame menu={MENU}>{children}</ManageFrame>
        </AreaProviders>
      </body>
    </html>
  );
}
