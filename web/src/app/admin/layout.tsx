import '../globals.css';

import type { Metadata } from 'next';

import { AreaProviders } from '@/components/layout/AreaProviders';

export const metadata: Metadata = { title: '관리자 콘솔' };

/** 메뉴와 로그인 확인은 로그인 화면을 뺀 (console) 묶음의 레이아웃이 맡는다 (002 admin-screens 2장) */
export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body className="bg-background font-sans text-admin-body text-text">
        <AreaProviders area="admin">{children}</AreaProviders>
      </body>
    </html>
  );
}
