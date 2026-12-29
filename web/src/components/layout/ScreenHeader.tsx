'use client';

import { ChevronLeft, Settings } from 'lucide-react';
import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';

import { NotificationBell } from '@/components/notification/NotificationBell';
import { AREAS } from '@/lib/area/area';

import { BackLink, type ParentScreen } from './BackLink';
import { isTabPath, SETTINGS_PATH } from './customerTabs';

type ScreenHeaderProps = {
  title?: string;
  /** 넓은 화면의 제목이 휴대폰 폭과 다를 때. `null`이면 화면 낭독기에만 읽힌다 */
  wideTitle?: string | null;
  /** 휴대폰 폭에서 위쪽 바 없이 뒤로 가기만 둔다. 제목은 화면 낭독기에만 읽힌다 */
  bare?: boolean;
  /** 휴대폰 폭의 하위 화면에서 위쪽 바 오른쪽에 두는 아이콘 버튼 */
  action?: React.ReactNode;
  /** 넓은 화면의 제목 위에 이름을 링크로 두는 상위 화면. 휴대폰 폭은 뒤로 가기가 같은 일을 한다 */
  parent?: ParentScreen;
};

/**
 * 손님 화면의 제목 (ui-design 6장)
 *
 * 휴대폰 폭에서는 위쪽 바, 넓은 화면에서는 본문 위의 큰 제목이다. 휴대폰 폭의 탭 화면에는 알림함과 설정, 그 밖에는 뒤로 가기를 보인다.
 */
export function ScreenHeader({ title, wideTitle = title, bare = false, action, parent }: ScreenHeaderProps) {
  const pathname = usePathname();
  const router = useRouter();
  const isTab = isTabPath(pathname);
  const sideWidth = isTab ? 'w-24' : 'w-12';
  const goBack = () => (window.history.length > 1 ? router.back() : router.push(AREAS.customer.home));
  return (
    <>
      {parent && (
        <div className="mb-1 flex max-md:hidden">
          <BackLink {...parent} />
        </div>
      )}
      <div
        className={`sticky top-0 z-10 -mx-4 mb-4 flex h-14 items-center bg-background px-1 ${wideTitle === null ? 'md:sr-only' : 'md:static md:mx-0 md:mb-6 md:h-auto md:px-0'} ${bare ? '' : 'max-md:border-b max-md:border-divider'} ${title ? '' : 'md:hidden'}`}
      >
        {/* 한쪽에만 아이콘이 있어도 제목이 화면 가운데에 오게 양쪽 폭을 같게 둠 */}
        <div className={`h-12 shrink-0 md:hidden ${sideWidth}`}>
          {!isTab && (
            <button
              type="button"
              aria-label="뒤로 가기"
              onClick={goBack}
              className="flex size-12 items-center justify-center"
            >
              <ChevronLeft aria-hidden className="size-6" />
            </button>
          )}
        </div>
        {title && (
          <h1
            className={`text-title md:text-display ${bare ? 'max-md:sr-only' : 'max-md:min-w-0 max-md:flex-1 max-md:truncate max-md:text-center'}`}
          >
            {wideTitle === title || wideTitle === null ? (
              title
            ) : (
              <>
                <span className="md:hidden">{title}</span>
                <span className="max-md:hidden">{wideTitle}</span>
              </>
            )}
          </h1>
        )}
        <div className={`ml-auto flex h-12 shrink-0 md:hidden ${sideWidth}`}>
          {isTab ? (
            <>
              <NotificationBell />
              <Link href={SETTINGS_PATH} aria-label="설정" className="flex size-12 items-center justify-center">
                <Settings aria-hidden className="size-6" />
              </Link>
            </>
          ) : (
            action
          )}
        </div>
      </div>
    </>
  );
}
