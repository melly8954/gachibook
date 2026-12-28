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
  /** 번호만 받는 칸. 다른 글자가 있으면 브라우저가 알리고 검색하지 않는다 */
  digits?: boolean;
  /** 있으면 고르기 칸, 없으면 글 입력 칸 */
  options?: { value: string; label: string }[];
  /** 고르지 않았을 때의 항목 이름. 없으면 "전체" */
  emptyLabel?: string;
  /** 늘 하나가 골라져 있는 칸. "전체"가 없고, 다른 조건의 기준일 뿐이라 적용 중인 조건으로 보이지 않는다 */
  alwaysChosen?: boolean;
  /** 적용 중인 조건에 보일 이름. 없으면 `label` */
  conditionLabel?: string;
  /** 고르는 즉시 부른다. 다른 칸의 항목이 이 값에 달려 있을 때 쓴다 */
  onChange?: (value: string) => void;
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
      {fields.map(({
        name,
        label,
        placeholder,
        type = 'text',
        options,
        digits,
        emptyLabel = '전체',
        alwaysChosen,
        onChange,
      }) => (
        <div key={name} className="flex min-w-40 flex-col gap-1">
          <label htmlFor={`${id}-${name}`} className="text-admin-label">
            {label}
          </label>
          {options ? (
            <Select
              // 항목을 늦게 받아도 주소의 값이 골라지게 다시 그림
              key={options.map(({ value }) => value).join()}
              id={`${id}-${name}`}
              name={name}
              defaultValue={filterValue(control.params, name, control.spec)}
              onChange={(event) => onChange?.(event.target.value)}
            >
              {!alwaysChosen && <option value="">{emptyLabel}</option>}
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
              {...(digits && { inputMode: 'numeric', pattern: '[0-9]*', maxLength: 18, title: '숫자만 입력하십시오.' })}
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
