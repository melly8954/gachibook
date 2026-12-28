'use client';

import { changeConditions, parseConditions, resetConditions, type ConditionChanges } from '@gachibook/shared';
import { useSearchParams } from 'next/navigation';

import { useHostById } from '@/lib/program/programHosts';
import { replaceConditions } from '@/lib/program/programs';

import { SearchBox } from './SearchBox';

/** C-02의 검색창. 휴대폰 폭은 본문에, 넓은 화면은 상단 메뉴에 둔다 (007 C-02) */
export function ListSearchBox() {
  const { hostId, keyword } = parseConditions(useSearchParams());
  const host = useHostById(hostId)?.[0];
  const change = (changes: ConditionChanges) => replaceConditions((current) => changeConditions(current, changes));
  return (
    <SearchBox
      keyword={keyword}
      onSearch={(next) => change({ keyword: next })}
      onHost={({ id }) => replaceConditions((current) => ({ ...resetConditions(current), hostId: id }))}
      list={{
        host,
        onType: (next) => change({ keyword: next }),
        onClearHost: () => change({ hostId: 0 }),
      }}
    />
  );
}
