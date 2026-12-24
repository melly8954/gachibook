'use client';

import { ChevronLeft } from 'lucide-react';
import { usePathname, useRouter } from 'next/navigation';

import { AREAS } from '@/lib/area/area';

import { isTabPath } from './customerTabs';

/**
 * 손님 화면의 제목 (ui-design 6장)
 *
 * 휴대폰 폭에서는 위쪽 바, 넓은 화면에서는 본문 위의 큰 제목이다. 탭 화면이 아니면 휴대폰 폭에 뒤로 가기를 보인다.
 */
export function ScreenHeader({ title }: { title?: string }) {
  const pathname = usePathname();
  const router = useRouter();
  const goBack = () => (window.history.length > 1 ? router.back() : router.push(AREAS.customer.home));
  return (
    <div
      className={`sticky top-0 z-10 -mx-4 mb-4 flex h-14 items-center border-b border-divider bg-background px-4 md:static md:mx-0 md:mb-6 md:h-auto md:border-0 md:px-0 ${title ? '' : 'md:hidden'}`}
    >
      {!isTabPath(pathname) && (
        <button
          type="button"
          aria-label="뒤로 가기"
          onClick={goBack}
          className="-ml-3 flex size-12 items-center justify-center md:hidden"
        >
          <ChevronLeft aria-hidden className="size-6" />
        </button>
      )}
      {title && <h1 className="text-title md:text-display">{title}</h1>}
    </div>
  );
}
