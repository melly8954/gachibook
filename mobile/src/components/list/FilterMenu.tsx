import { useState } from 'react';

import { Sheet } from '@/components/ui/Sheet';

import { Chip } from './Chip';

type FilterMenuProps = {
  name: string;
  /** 고른 값의 수. 0이면 고르지 않은 모양이다 */
  count: number;
  children: React.ReactNode;
};

/** 누르면 고를 값을 아래에서 올라오는 창으로 보이는 필터 칩 (ui-design 8장) */
export function FilterMenu({ name, count, children }: FilterMenuProps) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <Chip opensMenu selected={count > 0} onPress={() => setOpen(true)}>
        {count > 0 ? `${name} ${count}` : name}
      </Chip>
      <Sheet open={open} title={name} onClose={() => setOpen(false)}>
        {children}
      </Sheet>
    </>
  );
}
