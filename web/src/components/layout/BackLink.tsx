'use client';

import { ArrowLeft } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useRef } from 'react';

import { returnToList, useLastListHref } from '@/lib/list/listReturn';

/** 상위 화면으로 돌아가는 링크. 상위 화면이 목록이면 보던 조건과 자리로 돌아간다 (001 FR-008) */
export function BackLink({ href, label = '목록' }: { href: string; label?: string }) {
  const target = useLastListHref(href);
  const link = useRef<HTMLAnchorElement>(null);

  useEffect(() => {
    // 이탈 경고가 document에서 클릭을 멈춰 onClick이 불리지 않을 수 있으므로 그보다 먼저 받음
    const onClick = (event: MouseEvent) => {
      if (event.target instanceof Node && link.current?.contains(event.target)) {
        returnToList(href);
      }
    };
    window.addEventListener('click', onClick, { capture: true });
    return () => window.removeEventListener('click', onClick, { capture: true });
  }, [href]);

  return (
    <Link ref={link} href={target} className="mb-2 inline-flex items-center gap-1 rounded-admin-control font-bold text-primary">
      <ArrowLeft aria-hidden className="size-4" />
      {label}
    </Link>
  );
}
