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
    // PC에 설치된 브라우저로 돌릴 때 사용 (예: msedge)
    channel: process.env.E2E_CHANNEL,
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: {
    command: `pnpm build && node node_modules/next/dist/bin/next start --port ${PORT}`,
    url: `http://localhost:${PORT}`,
    env: { E2E_PAGES: '1' },
    timeout: 180_000,
    // 옛 서버가 새 빌드 파일을 섞어 읽으면 엉뚱하게 실패하므로, 포트가 쓰이고 있으면 멈춤
    reuseExistingServer: false,
  },
});
