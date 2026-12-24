import { TruncatedText } from './TruncatedText';

type ColumnBase = { key: string; header: string };

export type Column<T> =
  /** 이름, 제목, 사유처럼 길이가 정해지지 않은 글. 길면 줄인다 */
  | (ColumnBase & { text: (row: T) => string; href?: (row: T) => string })
  /** 번호, 일시, 금액, 연락처, 상태. 줄이지 않는다 */
  | (ColumnBase & { render: (row: T, index: number) => React.ReactNode; align?: 'right' });

type DataTableProps<T> = {
  /** 화면 낭독기가 읽는 표 이름 */
  caption: string;
  columns: Column<T>[];
  rows: T[];
  rowKey: (row: T) => React.Key;
};

/** 관리 화면의 표. 본문보다 넓으면 표만 가로로 스크롤한다 (ui-design 8장) */
export function DataTable<T>({ caption, columns, rows, rowKey }: DataTableProps<T>) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full whitespace-nowrap tabular-nums">
        <caption className="sr-only">{caption}</caption>
        <thead className="bg-surface">
          <tr>
            {columns.map((column) => (
              <th key={column.key} scope="col" className={`h-11 px-4 text-admin-subtitle ${alignClass(column)}`}>
                {column.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, index) => (
            <tr key={rowKey(row)} className="border-t border-divider">
              {columns.map((column) => (
                <td key={column.key} className={`h-11 px-4 ${alignClass(column)}`}>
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

export function CellContent<T>({ column, row, index }: { column: Column<T>; row: T; index: number }) {
  return 'text' in column ? (
    <TruncatedText text={column.text(row)} href={column.href?.(row)} />
  ) : (
    column.render(row, index)
  );
}

export const alignClass = (column: object) => ('align' in column && column.align === 'right' ? 'text-right' : 'text-left');
