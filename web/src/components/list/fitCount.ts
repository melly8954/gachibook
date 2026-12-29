/** 한 줄에 보일 조건의 수. 넘치면 "+N개 더" 버튼의 자리를 빼고 세며, 첫 조건은 늘 보인다 */
export function fitCount(widths: number[], room: number, more: number, gap: number): number {
  const count = (limit: number) => {
    let used = -gap;
    const overflow = widths.findIndex((width) => (used += width + gap) > limit);
    return overflow < 0 ? widths.length : overflow;
  };
  return count(room) === widths.length ? widths.length : Math.max(count(room - more - gap), 1);
}
