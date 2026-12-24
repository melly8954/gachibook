import type { NextConfig } from 'next';

const API_ORIGIN = process.env.API_ORIGIN ?? 'http://localhost:8080';

const nextConfig: NextConfig = {
  // 작업 규칙의 원천은 루트 CLAUDE.md라 next dev가 web/AGENTS.md를 만들지 않게 함
  agentRules: false,
  // page.e2e.tsx는 공통 부품을 확인하는 e2e 전용 화면이라 e2e 빌드에만 넣음
  pageExtensions: ['tsx', 'ts', ...(process.env.E2E_PAGES === '1' ? ['e2e.tsx'] : [])],
  transpilePackages: ['@gachibook/api-types', '@gachibook/design-tokens', '@gachibook/shared'],
  experimental: {
    // 10MB를 넘는 본문은 잘려서 넘어가므로, 서버가 413으로 답하는 50MB까지 그대로 전달 (001 research R8)
    proxyClientMaxBodySize: '51mb',
  },
  // 개발에서 웹과 API를 같은 출처로 보이게 하는 전달 (001 research R2)
  async rewrites() {
    return [{ source: '/api/:path*', destination: `${API_ORIGIN}/api/:path*` }];
  },
};

export default nextConfig;
