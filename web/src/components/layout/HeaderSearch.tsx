'use client';

import { parseConditions } from '@gachibook/shared';
import { usePathname } from 'next/navigation';

import { ListSearchBox } from '@/components/program/ListSearchBox';
import { SearchBox } from '@/components/program/SearchBox';
import { useGuardedPush } from '@/lib/form/useLeaveGuard';
import { PROGRAMS_PATH, programsUrl } from '@/lib/program/programs';

const NO_CONDITIONS = parseConditions(new URLSearchParams());

/** 상단 메뉴의 검색창. C-02에서는 보던 조건에 더하고, 다른 화면에서는 C-02를 연다 (007 C-02) */
export function HeaderSearch() {
  const push = useGuardedPush();
  if (usePathname() === PROGRAMS_PATH) {
    return <ListSearchBox />;
  }
  return (
    <SearchBox
      keyword=""
      onSearch={(keyword) => push(programsUrl({ ...NO_CONDITIONS, keyword }))}
      onHost={({ id }) => push(programsUrl({ ...NO_CONDITIONS, hostId: id }))}
    />
  );
}
