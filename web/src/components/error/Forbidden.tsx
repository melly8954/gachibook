'use client';

import { Lock } from 'lucide-react';

import { useArea } from '@/lib/area/AreaProvider';

import { ErrorPanel } from './ErrorPanel';

/** E-02 권한 없음 */
export function Forbidden() {
  const { area, copy } = useArea();
  return (
    <ErrorPanel
      icon={Lock}
      title={copy.forbiddenTitle}
      body={copy.forbiddenBody}
      // 006 시나리오 5: 승인 전인 회원이 심사 상태를 보러 갈 수 있게 함
      link={area === 'host' ? { href: '/me/host-application', label: '입점 신청 상태 보기' } : undefined}
    />
  );
}
