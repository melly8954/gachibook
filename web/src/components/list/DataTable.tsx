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

type DataTableProps<T> = {
  /** 화면 낭독기가 읽는 표 이름 */
  caption: string;
  columns: Column<T>[];
  rows: T[];
  rowKey: (row: T) => React.Key;
};

const ROW_CLASS =
  'group border-t border-divider has-[[data-row-link]]:cursor-pointer has-[[data-row-link]]:hover:bg-surface';

/** 관리 화면의 표. 본문보다 넓으면 표만 가로로 스크롤한다 (ui-design 8장) */
export function DataTable<T>({ caption, columns, rows, rowKey }: DataTableProps<T>) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full whitespace-nowrap tabular-nums">
        <caption className="sr-only">{caption}</caption>
        <thead className="bg-surface">
          <tr>
            {columns.map((column) => (
              <th key={column.key} scope="col" className={`h-11 px-4 text-admin-subtitle ${alignClass(column)} ${isPinned(column) ? 'sticky right-0 border-l border-divider bg-surface' : ''}`}>
                {column.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, index) => (
            <tr key={rowKey(row)} onClick={openDetail} className={ROW_CLASS}>
              {columns.map((column) => (
                <td key={column.key} className={`h-11 px-4 ${alignClass(column)} ${isPinned(column) ? 'sticky right-0 border-l border-divider bg-card group-has-[[data-row-link]]:group-hover:bg-surface' : ''}`}>
                  <CellContent column={column} row={row} index={index} />
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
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

const isPinned = (column: object) => 'pinned' in column && column.pinned === true;

export const alignClass = (column: object) => ('align' in column && column.align === 'right' ? 'text-right' : 'text-left');
