import { randomBytes } from 'node:crypto';

import { defineConfig, devices } from '@playwright/test';

import { API_ORIGIN, API_PORT, BOOTSTRAP_ADMIN, SERVER_LOG, STOP_PORT } from './e2e/realServer';

const PORT = 3100;

const GRADLE = process.platform === 'win32' ? '.\\gradlew.bat' : './gradlew';
const CHROME = { ...devices['Desktop Chrome'], channel: process.env.E2E_CHANNEL };
const OPERATOR_FIRST_LOGIN = 'operator-first-login.spec.ts';
// 최고 관리자의 승인이 필요한 테스트
const GUEST_PROGRAM = ['program-search.spec.ts', 'program-detail.spec.ts', 'program-preview.spec.ts'];
const APPROVED_HOST = [
  'admin-audit-log.spec.ts',
  'admin-export.spec.ts',
  'admin-operations.spec.ts',
  'announcement.spec.ts',
  'booking.spec.ts',
  'home-content.spec.ts',
  'host-onboarding.spec.ts',
  'host-program.spec.ts',
  'notification.spec.ts',
  ...GUEST_PROGRAM,
];

const randomKey = () => randomBytes(32).toString('base64');

// 대부분의 테스트는 서버 응답을 흉내 낸다. 흉내 내지 않은 요청은 빈 DB로 띄운 실제 서버로 간다 (002 T046)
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
    { name: 'chromium', use: CHROME, testIgnore: [OPERATOR_FIRST_LOGIN, ...APPROVED_HOST] },
    // 최초 운영자 계정은 한 번만 처음 로그인할 수 있어, 그 로그인을 남긴 뒤에 호스트 테스트가 이어 씀 (005 T051)
    { name: 'operator', use: CHROME, testMatch: OPERATOR_FIRST_LOGIN },
    { name: 'approved-host', use: CHROME, testMatch: APPROVED_HOST, dependencies: ['operator'] },
    // 손님 화면이라 Safari에서도 확인하되, 프로그램을 만들려면 최고 관리자의 승인이 필요해 따로 둠 (007 T030)
    { name: 'approved-host-webkit', use: { ...devices['Desktop Safari'] }, testMatch: GUEST_PROGRAM, dependencies: ['operator'] },
    // 아이폰 손님의 Safari 확인용. 관리자 콘솔은 Chrome과 Edge만 지원하므로 전용 테스트를 뺌 (001 research R1)
    { name: 'webkit', use: { ...devices['Desktop Safari'] }, testIgnore: ['admin-*.spec.ts', OPERATOR_FIRST_LOGIN, ...APPROVED_HOST] },
  ],
  globalTeardown: './e2e/stopServer.ts',
  webServer: [
    {
      command: `pnpm build && node node_modules/next/dist/bin/next start --port ${PORT}`,
      url: `http://localhost:${PORT}`,
      env: { E2E_PAGES: '1', API_ORIGIN, WEB_BASE_URL: `http://localhost:${PORT}`, NEXT_PUBLIC_MAP_PROVIDER: 'none' },
      timeout: 180_000,
      // 옛 서버가 새 빌드 파일을 섞어 읽으면 엉뚱하게 실패하므로, 포트가 쓰이고 있으면 멈춤
      reuseExistingServer: false,
    },
    // 다른 준비가 실패했을 때 DB가 남지 않게 마지막에 띄움
    {
      command: `${GRADLE} e2eServer --console=plain`,
      cwd: '../server',
      url: `${API_ORIGIN}/actuator/health`,
      env: {
        E2E_STOP_PORT: String(STOP_PORT),
        SERVER_PORT: String(API_PORT),
        // 메일을 보내지 않고 로그 파일에 남겨, 테스트가 인증 코드와 링크를 읽음 (004 T053)
        GACHIBOOK_MAIL_TYPE: 'log',
        LOGGING_FILE_NAME: SERVER_LOG,
        WEB_BASE_URL: `http://localhost:${PORT}`,
        JWT_SECRET: randomKey(),
        OTP_ENCRYPTION_KEY: randomKey(),
        BOOTSTRAP_ADMIN_EMAIL: BOOTSTRAP_ADMIN.email,
        BOOTSTRAP_ADMIN_NAME: BOOTSTRAP_ADMIN.name,
        BOOTSTRAP_ADMIN_PASSWORD: BOOTSTRAP_ADMIN.password,
      },
      // CI에서는 의존성 내려받기와 컴파일까지 포함
      timeout: 600_000,
      reuseExistingServer: false,
    },
  ],
});
