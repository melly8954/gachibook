/** 상세의 호스트 이름 아래 한 줄. 예: 프로그램 3개 · 2026년 12월부터 활동. 0개이거나 세지 못했으면 수를 뺀다 (007 C-03) */
export function hostSummary(activeSince: string, programCount: number | undefined): string {
  const [year, month] = activeSince.split('-').map(Number);
  const since = `${year}년 ${month}월부터 활동`;
  return programCount ? `프로그램 ${programCount}개 · ${since}` : since;
}
