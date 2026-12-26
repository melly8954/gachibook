import '../globals.css';

import type { Metadata } from 'next';

import { AreaProviders } from '@/components/layout/AreaProviders';

export const metadata: Metadata = { title: '호스트 센터' };

/** 메뉴와 호스트 확인은 로그인 화면을 뺀 (center) 묶음의 레이아웃이 맡는다 (005 screens 1장) */
export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body className="bg-background font-sans text-admin-body text-text">
        <AreaProviders area="host">{children}</AreaProviders>
      </body>
    </html>
  );
}
