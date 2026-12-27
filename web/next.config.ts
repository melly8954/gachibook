import type { NextConfig } from 'next';

import { API_ORIGIN, WEB_BASE_URL } from './src/lib/serverEnv';

const nextConfig: NextConfig = {
  // 작업 규칙의 원천은 루트 CLAUDE.md라 next dev가 web/AGENTS.md를 만들지 않게 함
  agentRules: false,
  // page.e2e.tsx는 공통 부품을 확인하는 e2e 전용 화면이라 e2e 빌드에만 넣음
  pageExtensions: ['tsx', 'ts', ...(process.env.E2E_PAGES === '1' ? ['e2e.tsx'] : [])],
  transpilePackages: ['@gachibook/api-types', '@gachibook/design-tokens', '@gachibook/shared'],
  // 휴대폰에서 PC의 IP로 열면 개발 서버가 막으므로 웹의 기준 주소를 허용. 개발 서버에만 쓰임 (007 research R7)
  allowedDevOrigins: [new URL(WEB_BASE_URL).hostname],
  experimental: {
    // 10MB를 넘는 본문은 잘려서 넘어가므로, 서버가 413으로 답하는 50MB까지 그대로 전달 (001 research R8)
    proxyClientMaxBodySize: '51mb',
  },
  // 다른 사이트가 지도 화면을 끼워 넣어 지도의 무료 한도를 쓰지 못하게 함 (007 research R7)
  async headers() {
    return [
      { source: '/embed/map', headers: [{ key: 'Content-Security-Policy', value: "frame-ancestors 'none'" }] },
      // 고친 서비스 워커가 바로 쓰이게 브라우저가 오래 저장하지 않게 함 (009 research R8)
      { source: '/sw.js', headers: [{ key: 'Cache-Control', value: 'no-cache' }] },
    ];
  },
  // 개발에서 웹과 API를 같은 출처로 보이게 하는 전달 (001 research R2)
  async rewrites() {
    return [{ source: '/api/:path*', destination: `${API_ORIGIN}/api/:path*` }];
  },
};

export default nextConfig;
