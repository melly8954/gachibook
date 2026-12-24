import '../globals.css';

import type { Metadata } from 'next';
import Link from 'next/link';

import { AreaProviders } from '@/components/layout/AreaProviders';
import { ManageFrame, type MenuGroup } from '@/components/layout/ManageFrame';

export const metadata: Metadata = { title: '호스트 센터' };

const MENU: MenuGroup[] = [{ items: [{ href: '/host', label: '첫 화면' }] }];

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body className="bg-background font-sans text-admin-body text-text">
        <AreaProviders area="host">
          <ManageFrame
            menu={MENU}
            topRight={
              <Link href="/" className="font-bold text-primary">
                손님 화면으로
              </Link>
            }
          >
            {children}
          </ManageFrame>
        </AreaProviders>
      </body>
    </html>
  );
}
