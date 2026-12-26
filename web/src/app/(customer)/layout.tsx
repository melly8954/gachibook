import '../globals.css';

import type { Metadata } from 'next';
import { cookies } from 'next/headers';

import { AreaProviders } from '@/components/layout/AreaProviders';
import { CustomerFrame } from '@/components/layout/CustomerFrame';
import { ThemeSync } from '@/components/theme/ThemeSync';
import { WEB_BASE_URL } from '@/lib/serverEnv';
import { SYSTEM_THEME_SCRIPT, THEME_COOKIE, toThemeMode } from '@/lib/theme/theme';

const TITLE = '가치북';
const DESCRIPTION = '함께 배우고 만드는 원데이 클래스를 찾아 예약해요.';

/** 서비스 기본 미리보기. 화면이 따로 정하지 않으면 링크를 공유할 때 이것이 보인다 (007 research R12) */
export const metadata: Metadata = {
  metadataBase: new URL(WEB_BASE_URL),
  title: TITLE,
  description: DESCRIPTION,
  openGraph: { siteName: TITLE, title: TITLE, description: DESCRIPTION, type: 'website', locale: 'ko_KR' },
};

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
