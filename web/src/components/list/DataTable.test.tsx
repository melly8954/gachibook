import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { DataTable, type Column } from './DataTable';

type Row = { id: number; name: string };

const opened = vi.fn();
const deleted = vi.fn();
const onClick = (event: MouseEvent) => {
  const link = (event.target as Element).closest('a');
  if (link) {
    event.preventDefault();
    opened(link.getAttribute('href'), event.ctrlKey);
  }
};

beforeEach(() => {
  vi.stubGlobal('ResizeObserver', class { observe() {} disconnect() {} });
  document.addEventListener('click', onClick, { capture: true });
});
afterEach(() => {
  cleanup();
  document.removeEventListener('click', onClick, { capture: true });
  vi.unstubAllGlobals();
  vi.clearAllMocks();
});

const renderTable = (href?: (row: Row) => string) => {
  const columns: Column<Row>[] = [
    { key: 'name', header: '이름', text: ({ name }) => name, href },
    { key: 'id', header: '번호', render: ({ id }) => `${id}번` },
    {
      key: 'actions',
      header: '관리',
      render: () => (
        <span data-testid="actions">
          <button onClick={deleted}>삭제</button>
        </span>
      ),
    },
  ];
  render(<DataTable caption="목록" columns={columns} rows={[{ id: 7, name: '가온공방' }]} rowKey={({ id }) => id} />);
};

it('행의 어디를 눌러도 상세 링크를 한 번 연다', () => {
  renderTable(({ id }) => `/hosts/${id}`);
  fireEvent.click(screen.getByText('7번'));
  expect(opened.mock.calls).toEqual([['/hosts/7', false]]);
  fireEvent.click(screen.getByText('가온공방').closest('td')!);
  expect(opened).toHaveBeenCalledTimes(2);
  fireEvent.click(screen.getByRole('link', { name: '가온공방' }));
  expect(opened).toHaveBeenCalledTimes(3);
});

it('Ctrl을 누르고 행을 누르면 링크에도 그대로 전한다', () => {
  renderTable(({ id }) => `/hosts/${id}`);
  fireEvent.click(screen.getByText('7번'), { ctrlKey: true });
  expect(opened).toHaveBeenCalledWith('/hosts/7', true);
});

it('버튼과 버튼이 있는 칸은 상세를 열지 않는다', () => {
  renderTable(({ id }) => `/hosts/${id}`);
  fireEvent.click(screen.getByRole('button', { name: '삭제' }));
  fireEvent.click(screen.getByTestId('actions'));
  expect(deleted).toHaveBeenCalledTimes(1);
  expect(opened).not.toHaveBeenCalled();
});

it('상세 링크가 없는 행은 눌러도 아무 일도 없다', () => {
  renderTable();
  fireEvent.click(screen.getByText('7번'));
  expect(opened).not.toHaveBeenCalled();
});

// 012 A-26, ui-design 8장 "표"
describe('행 펼치기', () => {
  const rows = [
    { id: 1, name: '가온공방' },
    { id: 2, name: '흙과손' },
    { id: 3, name: '펼칠 것 없음' },
  ];
  const renderExpandable = () =>
    render(
      <DataTable
        caption="목록"
        columns={[{ key: 'name', header: '이름', text: ({ name }) => name }]}
        rows={rows}
        rowKey={({ id }) => id}
        expansion={{
          isExpandable: ({ id }) => id !== 3,
          rowLabel: ({ name }) => name,
          render: ({ name }) => <p>{`${name}의 내용`}</p>,
        }}
      />,
    );
  const toggle = (name: string) => screen.getByRole('button', { name: `${name} 자세히` });

  it('버튼으로 여러 행을 함께 펼치고 접으며, 내용은 그 행 바로 아래에 표 전체 폭으로 보인다', () => {
    renderExpandable();
    expect(toggle('가온공방').getAttribute('aria-expanded')).toBe('false');
    expect(screen.queryByText('가온공방의 내용')).toBeNull();

    fireEvent.click(toggle('가온공방'));
    fireEvent.click(toggle('흙과손'));
    expect(toggle('가온공방').getAttribute('aria-expanded')).toBe('true');
    const content = screen.getByText('가온공방의 내용').closest('tr')!;
    expect(content.previousElementSibling).toBe(toggle('가온공방').closest('tr'));
    expect(content.querySelector('td')!.colSpan).toBe(2);
    expect(content.id).toBe(toggle('가온공방').getAttribute('aria-controls'));
    expect(screen.getByText('흙과손의 내용')).toBeTruthy();

    fireEvent.click(toggle('가온공방'));
    expect(screen.queryByText('가온공방의 내용')).toBeNull();
    expect(screen.getByText('흙과손의 내용')).toBeTruthy();
  });

  it('키보드로 닿는 버튼이고, 펼칠 것이 없는 행에는 없다', () => {
    renderExpandable();
    expect(screen.getAllByRole('button')).toHaveLength(2);
    toggle('가온공방').focus();
    expect(document.activeElement).toBe(toggle('가온공방'));
    expect(toggle('가온공방').tagName).toBe('BUTTON');
  });

  it('쓰지 않는 표에는 펼치는 열이 없다', () => {
    renderTable();
    expect(screen.getAllByRole('columnheader')).toHaveLength(3);
  });
});
