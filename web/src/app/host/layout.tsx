import '../globals.css';

import type { Metadata } from 'next';

export const metadata: Metadata = { title: '호스트 센터' };

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body className="bg-background font-sans text-admin-body text-text">{children}</body>
    </html>
  );
}
