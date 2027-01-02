'use client';

import { ChevronDown } from 'lucide-react';
import { Fragment, useId, useState } from 'react';

import { TruncatedText } from './TruncatedText';

type ColumnBase = { key: string; header: string };

export type Column<T> =
  /** 이름, 제목, 사유처럼 길이가 정해지지 않은 글. 길면 줄인다 */
  | (ColumnBase & { text: (row: T) => string; href?: (row: T) => string })
  /** 번호, 일시, 금액, 연락처, 상태. 줄이지 않는다 */
  | (ColumnBase & {
      render: (row: T, index: number) => React.ReactNode;
      align?: 'right';
      /** 표를 가로로 스크롤해도 오른쪽에 남는 열. 맨 끝 열에만 쓴다 */
      pinned?: boolean;
    });

/** 여러 건 고르기 (ui-design 8장) */
export type Selection<T> = {
  /** 고른 행의 번호 */
  selected: readonly number[];
  onChange: (selected: number[]) => void;
  /** 처리할 수 없는 행에는 체크 칸을 두지 않는다 */
  isSelectable: (row: T) => boolean;
  /** 화면 낭독기가 읽을 행의 이름 */
  rowLabel: (row: T) => string;
};

/** 행 펼치기 (ui-design 8장) */
export type Expansion<T> = {
  /** 펼칠 것이 없는 행에는 버튼을 두지 않는다 */
  isExpandable: (row: T) => boolean;
  /** 화면 낭독기가 읽을 행의 이름 */
  rowLabel: (row: T) => string;
  /** 행 바로 아래에 보일 내용. 펼쳤을 때만 그린다 */
  render: (row: T) => React.ReactNode;
};

type DataTableProps<T> = {
  /** 화면 낭독기가 읽는 표 이름 */
  caption: string;
  columns: Column<T>[];
  rows: T[];
  rowKey: (row: T) => React.Key;
  /** 쓰면 `rowKey`는 번호여야 한다 */
  selection?: Selection<T>;
  expansion?: Expansion<T>;
};

const ROW_CLASS =
  'group border-t border-divider has-[[data-row-link]]:cursor-pointer has-[[data-row-link]]:hover:bg-surface';

/** 관리 화면의 표. 본문보다 넓으면 표만 가로로 스크롤한다 (ui-design 8장) */
export function DataTable<T>({ caption, columns, rows, rowKey, selection, expansion }: DataTableProps<T>) {
  const id = useId();
  const [expanded, setExpanded] = useState<readonly React.Key[]>([]);
  const toggle = (key: React.Key) =>
    setExpanded((keys) => (keys.includes(key) ? keys.filter((other) => other !== key) : [...keys, key]));
  const contentId = (key: React.Key) => `${id}-${String(key)}`;
  return (
    <div className="overflow-x-auto">
      <table className="w-full whitespace-nowrap tabular-nums">
        <caption className="sr-only">{caption}</caption>
        <thead className="bg-surface">
          <tr>
            {expansion && (
              <th scope="col" className="w-11 pl-2 text-left">
                <span className="sr-only">자세히</span>
              </th>
            )}
            {selection && (
              <th scope="col" className="w-11 pl-4 text-left">
                <SelectAll keys={rows.filter(selection.isSelectable).map(rowKey).map(Number)} {...selection} />
              </th>
            )}
            {columns.map((column) => (
              <th key={column.key} scope="col" className={`h-11 px-4 text-admin-subtitle ${alignClass(column)} ${isPinned(column) ? `${PINNED_CLASS} bg-surface` : ''}`}>
                {column.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, index) => {
            const key = rowKey(row);
            const open = expansion !== undefined && expanded.includes(key) && expansion.isExpandable(row);
            return (
              <Fragment key={key}>
                <tr onClick={openDetail} className={ROW_CLASS}>
                  {expansion && (
                    <td className="pl-2">
                      {expansion.isExpandable(row) && (
                        <button
                          type="button"
                          aria-label={`${expansion.rowLabel(row)} 자세히`}
                          aria-expanded={open}
                          aria-controls={open ? contentId(key) : undefined}
                          onClick={() => toggle(key)}
                          className="flex size-8 items-center justify-center rounded-admin-control hover:bg-surface"
                        >
                          <ChevronDown aria-hidden className={`size-4 ${open ? 'rotate-180' : ''}`} />
                        </button>
                      )}
                    </td>
                  )}
                  {selection && (
                    <td className="pl-4">
                      {selection.isSelectable(row) && (
                        <SelectRow value={Number(rowKey(row))} label={selection.rowLabel(row)} {...selection} />
                      )}
                    </td>
                  )}
                  {columns.map((column) => (
                    <td key={column.key} className={`h-11 px-4 ${alignClass(column)} ${isPinned(column) ? `${PINNED_CLASS} bg-card group-has-[[data-row-link]]:group-hover:bg-surface` : ''}`}>
                      <CellContent column={column} row={row} index={index} />
                    </td>
                  ))}
                </tr>
                {open && (
                  <tr id={contentId(key)}>
                    <td
                      colSpan={columns.length + (selection ? 2 : 1)}
                      className="bg-surface px-4 py-3 whitespace-normal"
                    >
                      {expansion.render(row)}
                    </td>
                  </tr>
                )}
              </Fragment>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

type SelectProps = Pick<Selection<unknown>, 'selected' | 'onChange'>;

/** 지금 페이지의 고를 수 있는 행을 모두 고르거나 푸는 칸 */
function SelectAll({ keys, selected, onChange }: SelectProps & { keys: number[] }) {
  if (keys.length === 0) {
    return null;
  }
  const all = keys.every((key) => selected.includes(key));
  return (
    <CheckCell
      label="이 페이지 모두 선택"
      checked={all}
      indeterminate={!all && selected.length > 0}
      onChange={() => onChange(all ? [] : keys)}
    />
  );
}

function SelectRow({ value, label, selected, onChange }: SelectProps & { value: number; label: string }) {
  const checked = selected.includes(value);
  return (
    <CheckCell
      label={`${label} 선택`}
      checked={checked}
      onChange={() => onChange(checked ? selected.filter((key) => key !== value) : [...selected, value])}
    />
  );
}

type CheckCellProps = { label: string; checked: boolean; indeterminate?: boolean; onChange: () => void };

function CheckCell({ label, checked, indeterminate = false, onChange }: CheckCellProps) {
  return (
    // 칸이 작아 빗나가기 쉬우므로 둘레까지 누를 수 있게 함
    <label className="-m-2 inline-flex cursor-pointer p-2 align-middle">
      <input
        ref={(input) => {
          if (input) {
            input.indeterminate = indeterminate;
          }
        }}
        type="checkbox"
        aria-label={label}
        checked={checked}
        onChange={onChange}
        className="size-5 accent-primary"
      />
    </label>
  );
}

/** 상세 링크가 있는 행은 어디를 눌러도 그 링크를 누른 것과 같다 (001 FR-008) */
function openDetail(event: React.MouseEvent<HTMLTableRowElement>) {
  const row = event.currentTarget;
  const target = event.target as Element;
  const cell = target.closest('td');
  if (!cell || !row.contains(cell) || target.closest('a')) {
    return;
  }
  // 버튼이나 다른 링크를 누르려다 빗나간 때와 글을 끌어서 고른 때에는 옮기지 않음
  if (cell.querySelector('a:not([data-row-link]), button, input, select') || window.getSelection()?.toString()) {
    return;
  }
  const { ctrlKey, metaKey, shiftKey } = event;
  row
    .querySelector('[data-row-link]')
    ?.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, ctrlKey, metaKey, shiftKey }));
}

export function CellContent<T>({ column, row, index }: { column: Column<T>; row: T; index: number }) {
  return 'text' in column ? (
    <TruncatedText text={column.text(row)} href={column.href?.(row)} />
  ) : (
    column.render(row, index)
  );
}

// 테두리를 합친 표에서는 고정된 칸의 테두리가 스크롤할 때 사라져 그림자로 선을 그림
const PINNED_CLASS = 'sticky right-0 shadow-[inset_1px_0_0_var(--gb-divider)]';

const isPinned = (column: object) => 'pinned' in column && column.pinned === true;

export const alignClass = (column: object) => ('align' in column && column.align === 'right' ? 'text-right' : 'text-left');
