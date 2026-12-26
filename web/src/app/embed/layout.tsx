import '../globals.css';

import type { Metadata } from 'next';

export const metadata: Metadata = { title: '가치북', robots: { index: false } };

/** 앱의 웹뷰에 보이는 화면의 뼈대. 메뉴를 두지 않는다 (007 contracts/screens.md 1장) */
export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body>{children}</body>
    </html>
  );
}
