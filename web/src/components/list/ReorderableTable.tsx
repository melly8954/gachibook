'use client';

import { GripVertical } from 'lucide-react';
import { useId, useRef, useState } from 'react';

import { alignClass, CellContent, type Column } from './DataTable';

type ReorderableTableProps<T> = {
  /** 화면 낭독기가 읽는 표 이름 */
  caption: string;
  columns: Column<T>[];
  rows: T[];
  rowKey: (row: T) => number;
  /** 화면 낭독기가 읽는 행 이름 */
  rowName: (row: T) => string;
  /** 순서를 바꿀 수 없는 동안. 행을 고치거나 처리하는 중이다 */
  locked: boolean;
  /** 새 순서 저장. 실패하면 false를 돌려주고, 표는 원래 순서로 되돌린다 */
  onReorder: (rows: T[]) => Promise<boolean>;
  /** 고치는 행. 그 행 자리에 `editor`를 보인다 */
  editingKey?: number;
  /** 고치는 양식. `editingKey`가 없으면 새 항목이라 맨 뒤에 보인다 */
  editor?: React.ReactNode;
};

type Move<T> = { key: number; order: T[]; base: T[]; by: 'pointer' | 'keyboard'; saving: boolean };

/** 끌거나 키보드로 순서를 바꾸고, 행 자리에서 고치는 표 (003 research R8) */
export function ReorderableTable<T>({
  caption,
  columns,
  rows,
  rowKey,
  rowName,
  locked,
  onReorder,
  editingKey,
  editor,
}: ReorderableTableProps<T>) {
  const helpId = useId();
  const body = useRef<HTMLTableSectionElement>(null);
  const [move, setMove] = useState<Move<T> | null>(null);
  const [announcement, setAnnouncement] = useState('');
  // 화면이 다시 그려지기 전에 다음 입력이 와도 마지막 순서에서 이어가게 함
  const latest = useRef<Move<T> | null>(null);

  // 저장한 목록이 새로 들어오면 옮기던 순서는 쓰지 않음
  const shown = move?.base === rows ? move.order : rows;
  const current = () => (latest.current?.base === rows ? latest.current : null);
  const update = (next: Move<T> | null) => {
    latest.current = next;
    setMove(next);
  };

  const start = (key: number, by: Move<T>['by']) => {
    if (!locked && !current()) {
      update({ key, order: rows, base: rows, by, saving: false });
    }
  };

  const moveTo = (index: number) => {
    const moving = current();
    if (!moving || moving.saving || index < 0 || index >= moving.order.length) {
      return;
    }
    const from = moving.order.findIndex((row) => rowKey(row) === moving.key);
    if (from === index) {
      return;
    }
    const order = [...moving.order];
    const [row] = order.splice(from, 1);
    order.splice(index, 0, row);
    update({ ...moving, order });
    setAnnouncement(`${rowName(row)}, ${order.length}개 중 ${index + 1}번째`);
  };

  const cancel = () => {
    const moving = current();
    if (moving && !moving.saving) {
      update(null);
      setAnnouncement('순서 바꾸기를 취소했습니다.');
    }
  };

  const finish = async () => {
    const moving = current();
    if (!moving || moving.saving) {
      return;
    }
    if (moving.order.every((row, index) => row === moving.base[index])) {
      update(null);
      return;
    }
    update({ ...moving, saving: true });
    if (!(await onReorder(moving.order))) {
      update(null);
    }
  };

  const onKeyDown = (event: React.KeyboardEvent<HTMLButtonElement>, key: number) => {
    const moving = current();
    if (event.key === ' ' || event.key === 'Enter') {
      event.preventDefault();
      if (moving) {
        void finish();
      } else {
        start(key, 'keyboard');
        setAnnouncement('위아래 화살표로 옮기고, 스페이스로 저장하고, Esc로 취소합니다.');
      }
    } else if (event.key === 'Escape') {
      cancel();
    } else if (moving && (event.key === 'ArrowUp' || event.key === 'ArrowDown')) {
      event.preventDefault();
      const index = moving.order.findIndex((row) => rowKey(row) === moving.key);
      moveTo(index + (event.key === 'ArrowUp' ? -1 : 1));
      const handle = event.currentTarget;
      requestAnimationFrame(() => handle.scrollIntoView({ block: 'nearest' }));
    }
  };

  const onPointerMove = (event: React.PointerEvent) => {
    if (current()?.by !== 'pointer') {
      return;
    }
    const rects = [...(body.current?.rows ?? [])].map((row) => row.getBoundingClientRect());
    moveTo(rects.findIndex(({ top, bottom }) => event.clientY >= top && event.clientY < bottom));
  };

  const editorRow = editor && (
    <tr key="editor" className="border-t border-divider">
      <td colSpan={columns.length + 1} className="bg-surface p-4 whitespace-normal">
        {editor}
      </td>
    </tr>
  );

  return (
    <div className="overflow-x-auto">
      <table className="w-full whitespace-nowrap tabular-nums">
        <caption className="sr-only">{caption}</caption>
        <thead className="bg-surface">
          <tr>
            <th scope="col" className="h-11 w-24 px-4 text-left text-admin-subtitle">
              순서
            </th>
            {columns.map((column) => (
              <th key={column.key} scope="col" className={`h-11 px-4 text-admin-subtitle ${alignClass(column)}`}>
                {column.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody ref={body}>
          {shown.map((row, index) => {
            const key = rowKey(row);
            if (key === editingKey) {
              return editorRow;
            }
            const moving = move?.base === rows && move.key === key;
            return (
              <tr key={key} className={`border-t border-divider ${moving ? 'bg-selected' : ''}`}>
                <td className="h-11 px-4">
                  <span className="flex items-center gap-2">
                    <button
                      type="button"
                      aria-label={`${rowName(row)} 순서 바꾸기`}
                      aria-describedby={helpId}
                      aria-pressed={moving}
                      disabled={locked && !moving}
                      onKeyDown={(event) => onKeyDown(event, key)}
                      onBlur={() => current()?.by === 'keyboard' && cancel()}
                      onPointerDown={(event) => {
                        if (event.button === 0) {
                          event.currentTarget.setPointerCapture(event.pointerId);
                          start(key, 'pointer');
                        }
                      }}
                      onPointerMove={onPointerMove}
                      onPointerUp={() => current()?.by === 'pointer' && void finish()}
                      onPointerCancel={cancel}
                      className="-ml-2 cursor-grab! touch-none rounded-admin-control p-2 text-text-muted active:cursor-grabbing! disabled:cursor-default! disabled:text-text-disabled"
                    >
                      <GripVertical aria-hidden className="size-5" />
                    </button>
                    {index + 1}
                  </span>
                </td>
                {columns.map((column) => (
                  <td key={column.key} className={`h-11 px-4 ${alignClass(column)}`}>
                    <CellContent column={column} row={row} index={index} />
                  </td>
                ))}
              </tr>
            );
          })}
          {editingKey === undefined && editorRow}
        </tbody>
      </table>
      <p id={helpId} hidden>
        끌어서 옮기거나, 스페이스를 누른 뒤 위아래 화살표로 옮깁니다.
      </p>
      <p aria-live="polite" className="sr-only">
        {announcement}
      </p>
    </div>
  );
}
