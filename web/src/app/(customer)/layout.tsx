import '../globals.css';

import type { Metadata } from 'next';

export const metadata: Metadata = { title: '가치북' };

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body className="bg-background font-sans text-body text-text">{children}</body>
    </html>
  );
}
