import { defineConfig } from 'vitest/config';

export default defineConfig({
  // 표기 함수가 기기 시간대에 기대지 않는지 확인 (001 research R10)
  test: { env: { TZ: 'America/New_York' } },
});
