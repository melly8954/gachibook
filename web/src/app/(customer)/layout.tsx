import '../globals.css';

import type { Metadata } from 'next';
import { cookies } from 'next/headers';

import { AreaProviders } from '@/components/layout/AreaProviders';
import { CustomerFrame } from '@/components/layout/CustomerFrame';
import { ThemeSync } from '@/components/theme/ThemeSync';
import { SYSTEM_THEME_SCRIPT, THEME_COOKIE, toThemeMode } from '@/lib/theme/theme';

export const metadata: Metadata = { title: '가치북' };

export default async function RootLayout({ children }: { children: React.ReactNode }) {
  const mode = toThemeMode((await cookies()).get(THEME_COOKIE)?.value);
  return (
    // 시스템 모드는 스크립트가 data-theme을 먼저 바꾸므로 서버가 그린 값과 다를 수 있음
    <html lang="ko" data-theme={mode === 'dark' ? 'dark' : 'light'} suppressHydrationWarning>
      <head>{mode === 'system' && <script dangerouslySetInnerHTML={{ __html: SYSTEM_THEME_SCRIPT }} />}</head>
      <body className="bg-background font-sans text-body text-text">
        <ThemeSync mode={mode} />
        <AreaProviders area="customer">
          <CustomerFrame>{children}</CustomerFrame>
        </AreaProviders>
      </body>
    </html>
  );
}
