'use client';

import type { components } from '@gachibook/api-types';
import Link from 'next/link';
import { useState } from 'react';

import { categoryBackground, CategoryIcon } from '@/components/category/CategoryIcon';
import { Button } from '@/components/ui/Button';

type Category = components['schemas']['PublicCategoryList']['items'][number];

/** 처음에 보이는 개수. 한 줄에 4개씩 두 줄이다 (010 C-01) */
const FOLDED_COUNT = 8;

/** 넓은 화면에서 한 줄에 3개씩 두 줄로 나누는 개수 (ui-design 8장 "카테고리") */
const THREE_PER_ROW = [5, 6];

/** 홈의 카테고리 (010 C-01) */
export function CategoryGrid({ categories }: { categories: Category[] }) {
  const [unfolded, setUnfolded] = useState(false);
  const shown = unfolded ? categories : categories.slice(0, FOLDED_COUNT);
  const wideWidth = THREE_PER_ROW.includes(categories.length) ? 'md:mx-auto md:w-3/4 md:*:w-1/3' : '';
  return (
    <>
      <ul className={`flex flex-wrap gap-y-5 *:w-1/4 *:px-1.5 md:justify-center ${wideWidth}`}>
        {shown.map(({ id, name, icon }, index) => (
          <li key={id}>
            <Link href={`/programs?categoryId=${id}`} className="flex flex-col items-center gap-2 text-center text-caption">
              <span className={`flex size-16 items-center justify-center rounded-card text-text ${categoryBackground(index)}`}>
                <CategoryIcon name={icon} className="size-7" />
              </span>
              <span className="w-full wrap-anywhere">{name}</span>
            </Link>
          </li>
        ))}
      </ul>
      {categories.length > FOLDED_COUNT && (
        <Button variant="text" aria-expanded={unfolded} onClick={() => setUnfolded(!unfolded)} className="mt-2 w-full">
          {unfolded ? '접기' : '전체 보기'}
        </Button>
      )}
    </>
  );
}
