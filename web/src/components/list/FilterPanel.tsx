'use client';

import { useId } from 'react';

import { controlClass } from '@/components/form/fieldStyle';
import { Select } from '@/components/form/Select';
import { Button } from '@/components/ui/Button';
import { filterValue } from '@/lib/list/listParams';
import type { ListParamsControl } from '@/lib/list/useListParams';

export type FilterField = {
  name: string;
  label: string;
  placeholder?: string;
  /** 글 대신 날짜를 받는 칸 */
  type?: 'date';
  /** 있으면 고르기 칸, 없으면 글 입력 칸 */
  options?: { value: string; label: string }[];
};

type FilterPanelProps = { control: ListParamsControl; fields: FilterField[] };

/** 관리 목록의 검색 조건. "검색"을 눌러야 적용한다 (001 FR-018) */
export function FilterPanel({ control, fields }: FilterPanelProps) {
  const id = useId();
  const { filters } = control.params;
  const search = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const entries = [...new FormData(event.currentTarget)].map(([name, value]) => [name, String(value).trim()]);
    control.setFilters(Object.fromEntries(entries));
  };
  return (
    <form
      // 조건을 해제하거나 뒤로 가면 칸의 값도 주소에 맞게 다시 채움
      key={JSON.stringify(filters)}
      onSubmit={search}
      className="mb-5 flex flex-wrap items-end gap-3 rounded-admin-card border border-divider bg-card p-4"
    >
      {fields.map(({ name, label, placeholder, type = 'text', options }) => (
        <div key={name} className="flex min-w-40 flex-col gap-1">
          <label htmlFor={`${id}-${name}`} className="text-admin-label">
            {label}
          </label>
          {options ? (
            <Select id={`${id}-${name}`} name={name} defaultValue={filterValue(control.params, name, control.spec)}>
              <option value="">전체</option>
              {options.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </Select>
          ) : (
            <input
              id={`${id}-${name}`}
              name={name}
              type={type}
              defaultValue={filterValue(control.params, name, control.spec)}
              placeholder={placeholder}
              className={controlClass(true)}
            />
          )}
        </div>
      ))}
      <Button type="submit" variant="primary">
        검색
      </Button>
    </form>
  );
}
