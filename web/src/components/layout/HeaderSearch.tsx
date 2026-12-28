'use client';

import { changeConditions, parseConditions } from '@gachibook/shared';
import { usePathname, useSearchParams } from 'next/navigation';

import { SearchBox } from '@/components/program/SearchBox';
import { useGuardedPush } from '@/lib/form/useLeaveGuard';
import { PROGRAMS_PATH, programsUrl } from '@/lib/program/programs';

/** 상단 메뉴의 검색창. C-02에서는 보던 조건에 더하고, 다른 화면에서는 C-02를 연다 (007 C-02) */
export function HeaderSearch() {
  const isList = usePathname() === PROGRAMS_PATH;
  const params = useSearchParams();
  const push = useGuardedPush();

  const search = (keyword: string) => {
    if (isList) {
      const current = parseConditions(new URLSearchParams(window.location.search));
      window.history.replaceState(null, '', programsUrl(changeConditions(current, { keyword })));
      window.scrollTo(0, 0);
    } else {
      push(programsUrl(changeConditions(parseConditions(new URLSearchParams()), { keyword })));
    }
  };
  return <SearchBox keyword={isList ? parseConditions(params).keyword : ''} onSearch={search} />;
}
