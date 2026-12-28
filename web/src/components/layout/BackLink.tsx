'use client';

import { ChevronRight } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useRef } from 'react';

import { returnToList, useLastListHref } from '@/lib/list/listReturn';

/** 상위 화면의 주소와 이름 */
export type ParentScreen = { href: string; label: string };

/** 제목 위에 두는 상위 화면 링크. 상위 화면이 목록이면 보던 조건과 자리로 돌아간다 (001 FR-008, ui-design 6장) */
export function BackLink({ href, label }: ParentScreen) {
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
    <Link
      ref={link}
      href={target}
      className="inline-flex min-w-0 items-center gap-0.5 rounded-admin-control font-bold text-primary"
    >
      <span className="truncate">{label}</span>
      <ChevronRight aria-hidden className="size-4 shrink-0" />
    </Link>
  );
}
