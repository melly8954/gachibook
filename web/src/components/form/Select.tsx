'use client';

import { ChevronDown } from 'lucide-react';

import { useArea } from '@/lib/area/AreaProvider';

import { controlClass } from './fieldStyle';

/** 고르기 칸의 모양. 양식 안에서는 SelectField를 쓴다 */
export function Select(props: React.ComponentProps<'select'>) {
  const { isManage } = useArea();
  return (
    <span className="relative block">
      <select {...props} className={`${controlClass(isManage)} appearance-none pr-10`} />
      <ChevronDown aria-hidden className="pointer-events-none absolute inset-y-0 right-3 my-auto size-5" />
    </span>
  );
}
