/** 입력 칸의 테두리와 상태 (ui-design 8장). 테두리가 굵어져도 칸 크기가 바뀌지 않게 안쪽 선을 더한다 */
const BASE =
  'w-full border border-input-border bg-background text-text placeholder:text-text-muted ' +
  'focus:border-primary focus:outline-none focus:ring-1 focus:ring-inset focus:ring-primary ' +
  'aria-invalid:border-error aria-invalid:ring-1 aria-invalid:ring-inset aria-invalid:ring-error ' +
  'disabled:border-transparent disabled:bg-surface disabled:text-text-disabled';

export function controlClass(isManage: boolean, multiline = false): string {
  const shape = isManage ? 'rounded-admin-control px-3' : 'rounded-control px-4';
  const height = multiline ? 'min-h-24 py-2' : isManage ? 'h-9' : 'h-12';
  return `${BASE} ${shape} ${height}`;
}
