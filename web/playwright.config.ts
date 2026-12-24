import { defineConfig, devices } from '@playwright/test';

const PORT = 3100;

// 서버 응답은 테스트가 흉내 낸다. 실제 서버를 함께 띄우는 환경은 002 T046이 더한다
export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: Boolean(process.env.CI),
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['github'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: `http://localhost:${PORT}`,
    trace: 'retain-on-failure',
  },
  projects: [
    // channel은 PC에 설치된 브라우저로 돌릴 때 사용 (예: msedge)
    { name: 'chromium', use: { ...devices['Desktop Chrome'], channel: process.env.E2E_CHANNEL } },
    // 아이폰 손님의 Safari 확인용. 관리자 콘솔은 Chrome과 Edge만 지원하므로 전용 테스트를 뺌 (001 research R1)
    { name: 'webkit', use: { ...devices['Desktop Safari'] }, testIgnore: ['admin-*.spec.ts', 'operator-*.spec.ts'] },
  ],
  webServer: {
    command: `pnpm build && node node_modules/next/dist/bin/next start --port ${PORT}`,
    url: `http://localhost:${PORT}`,
    env: { E2E_PAGES: '1' },
    timeout: 180_000,
    // 옛 서버가 새 빌드 파일을 섞어 읽으면 엉뚱하게 실패하므로, 포트가 쓰이고 있으면 멈춤
    reuseExistingServer: false,
  },
});
