import type { NextConfig } from 'next';

const API_ORIGIN = process.env.API_ORIGIN ?? 'http://localhost:8080';

const nextConfig: NextConfig = {
  // 작업 규칙의 원천은 루트 CLAUDE.md라 next dev가 web/AGENTS.md를 만들지 않게 함
  agentRules: false,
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
